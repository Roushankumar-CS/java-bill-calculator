package com.example.billcalculator.web;

import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.MeterCalculationResult;
import com.example.billcalculator.model.StatePreset;
import com.example.billcalculator.service.BillPdfService;
import com.example.billcalculator.service.MeterReadingService;
import com.example.billcalculator.service.TariffCatalogService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * Serves the Smart Meter Reading page and PDF download using existing billing and PDF services.
 */
@Controller
public class MeterPageController {

    private final MeterReadingService meterReadingService;
    private final TariffCatalogService tariffCatalogService;
    private final BillPdfService billPdfService;

    public MeterPageController(
            MeterReadingService meterReadingService,
            TariffCatalogService tariffCatalogService,
            BillPdfService billPdfService) {
        this.meterReadingService = meterReadingService;
        this.tariffCatalogService = tariffCatalogService;
        this.billPdfService = billPdfService;
    }

    @ModelAttribute("states")
    public List<StatePreset> states() {
        return tariffCatalogService.allStates();
    }

    @ModelAttribute("categories")
    public ConsumerCategory[] categories() {
        return ConsumerCategory.values();
    }

    @ModelAttribute("billingPeriods")
    public BillingPeriod[] billingPeriods() {
        return BillingPeriod.values();
    }

    @ModelAttribute("currency")
    public String currency() {
        return tariffCatalogService.currency();
    }

    @GetMapping("/meter")
    public String meterPage(Model model) {
        MeterForm form = new MeterForm();
        form.setStateId(tariffCatalogService.defaultStateId());
        model.addAttribute("meterForm", form);
        addSelectedPreset(model, form.getStateId());
        return "meter";
    }

    @PostMapping("/meter")
    public String calculateFromMeter(
            @Valid @ModelAttribute("meterForm") MeterForm meterForm,
            BindingResult bindingResult,
            Model model) {
        addSelectedPreset(model, meterForm.getStateId());
        MeterCalculationResult result = computeIfValid(meterForm, bindingResult);
        if (result != null) {
            model.addAttribute("meterResult", result);
        }
        return "meter";
    }

    @PostMapping("/meter/pdf")
    public ResponseEntity<byte[]> downloadMeterPdf(
            @Valid @ModelAttribute("meterForm") MeterForm meterForm,
            BindingResult bindingResult) {
        MeterCalculationResult result = computeIfValid(meterForm, bindingResult);
        if (result == null) {
            return ResponseEntity.badRequest().build();
        }
        byte[] pdfBytes = billPdfService.renderPdf(result.bill());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"meter-electricity-bill.pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    private MeterCalculationResult computeIfValid(MeterForm form, BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return null;
        }
        try {
            return meterReadingService.calculateFromReadings(
                    form.getStateId(),
                    form.getCategory(),
                    form.getSanctionedLoadKw(),
                    form.getBillingPeriod(),
                    form.getPreviousReading(),
                    form.getCurrentReading());
        } catch (IllegalArgumentException ex) {
            bindingResult.reject("meter.calculation.error", ex.getMessage());
            return null;
        }
    }

    private void addSelectedPreset(Model model, String stateId) {
        try {
            model.addAttribute("selectedPreset", tariffCatalogService.getState(stateId));
        } catch (IllegalArgumentException ex) {
            model.addAttribute("selectedPreset", tariffCatalogService.getState(tariffCatalogService.defaultStateId()));
        }
    }
}
