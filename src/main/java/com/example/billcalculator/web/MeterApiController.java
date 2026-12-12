package com.example.billcalculator.web;

import com.example.billcalculator.model.MeterCalculationResult;
import com.example.billcalculator.service.MeterReadingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.Optional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST API endpoints for meter-reading bill calculation and OCR digit parsing.
 */
@RestController
@RequestMapping("/api/meter")
@Tag(name = "Electricity Toolkit API")
public class MeterApiController {

    private final MeterReadingService meterReadingService;

    public MeterApiController(MeterReadingService meterReadingService) {
        this.meterReadingService = meterReadingService;
    }

    @PostMapping("/calculate")
    @Operation(summary = "Calculate consumed units and bill breakdown from previous and current meter readings")
    public MeterCalculationResult calculate(@Valid @RequestBody MeterCalculationRequest request) {
        return meterReadingService.calculateFromReadings(
                request.state(),
                request.category(),
                request.sanctionedLoadKw(),
                request.billingPeriod(),
                request.previousReading(),
                request.currentReading());
    }

    @PostMapping("/parse-ocr")
    @Operation(summary = "Extract the most plausible whole-kWh meter reading from OCR text")
    public OcrParseResponse parseOcr(@RequestBody(required = false) Map<String, String> payload) {
        String rawText = payload == null ? "" : payload.getOrDefault("text", "");
        Optional<Integer> candidate = meterReadingService.extractCandidateReading(rawText);
        return new OcrParseResponse(candidate.isPresent(), candidate.orElse(null));
    }

    public record OcrParseResponse(boolean detected, Integer reading) {}
}
