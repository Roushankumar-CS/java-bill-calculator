package com.example.billcalculator.web;

import com.example.billcalculator.model.Bill;
import com.example.billcalculator.model.BillCalculationInput;
import com.example.billcalculator.model.TouUnits;
import com.example.billcalculator.service.BillCalculatorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing the JSON bill calculation endpoint.
 */
@RestController
@RequestMapping("/api")
@Tag(name = "Electricity Toolkit API")
public class BillApiController {

    private final BillCalculatorService billCalculatorService;

    public BillApiController(BillCalculatorService billCalculatorService) {
        this.billCalculatorService = billCalculatorService;
    }

    @PostMapping("/calculate")
    @Operation(summary = "Calculate an electricity bill for a state preset, consumer category, and consumption")
    public Bill calculate(@Valid @RequestBody CalculationRequest request) {
        TouUnits touUnits = request.touUnits() == null ? null : request.touUnits().toDomain();
        if (touUnits == null && request.units() == null) {
            throw new IllegalArgumentException(
                    "Units is required and must be between 0 and " + BillCalculatorService.MAX_UNITS + ".");
        }
        int units = touUnits != null ? touUnits.totalUnits() : request.units();
        return billCalculatorService.calculate(new BillCalculationInput(
                request.state(),
                request.category(),
                units,
                request.sanctionedLoadKw(),
                request.billingPeriod(),
                touUnits,
                null));
    }
}
