package com.example.billcalculator.web;

import com.example.billcalculator.model.ApplianceEstimate;
import com.example.billcalculator.model.SolarEstimate;
import com.example.billcalculator.model.StatePreset;
import com.example.billcalculator.service.ApplianceEstimatorService;
import com.example.billcalculator.service.SolarEstimatorService;
import com.example.billcalculator.service.TariffCatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for state presets, appliance estimation, and rooftop solar estimation.
 */
@RestController
@RequestMapping("/api")
@Tag(name = "Electricity Toolkit API", description = "Bill calculation, state presets, appliance estimator, and solar estimator")
public class ToolkitApiController {

    private final TariffCatalogService tariffCatalogService;
    private final ApplianceEstimatorService applianceEstimatorService;
    private final SolarEstimatorService solarEstimatorService;

    public ToolkitApiController(
            TariffCatalogService tariffCatalogService,
            ApplianceEstimatorService applianceEstimatorService,
            SolarEstimatorService solarEstimatorService) {
        this.tariffCatalogService = tariffCatalogService;
        this.applianceEstimatorService = applianceEstimatorService;
        this.solarEstimatorService = solarEstimatorService;
    }

    @GetMapping("/states")
    @Operation(summary = "List all illustrative state tariff presets loaded from YAML")
    public List<StatePreset> states() {
        return tariffCatalogService.allStates();
    }

    @PostMapping("/appliances/estimate")
    @Operation(summary = "Estimate monthly kWh consumption, cost ranking, and bill from appliances")
    public ApplianceEstimate estimateAppliances(@Valid @RequestBody ApplianceEstimateRequest request) {
        BigDecimal loadKw = request.sanctionedLoadKw() == null ? new BigDecimal("2.0") : request.sanctionedLoadKw();
        return applianceEstimatorService.estimate(
                request.state(),
                request.category(),
                loadKw,
                request.toDomainItems());
    }

    @PostMapping("/solar/estimate")
    @Operation(summary = "Estimate rooftop solar generation, bill savings, payback years, and CO2 avoided")
    public SolarEstimate estimateSolar(@Valid @RequestBody SolarEstimateRequest request) {
        return solarEstimatorService.estimate(
                request.state(),
                request.rooftopKw(),
                request.sunlightHours(),
                request.systemCostPerKw(),
                request.monthlyConsumption());
    }
}
