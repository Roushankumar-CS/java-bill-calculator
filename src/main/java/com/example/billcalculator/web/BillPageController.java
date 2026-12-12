package com.example.billcalculator.web;

import com.example.billcalculator.model.Bill;
import com.example.billcalculator.model.BillCalculationInput;
import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.CategoryTariff;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.StatePreset;
import com.example.billcalculator.model.TouUnits;
import com.example.billcalculator.service.BillCalculatorService;
import com.example.billcalculator.service.BillPdfService;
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
 * Thin MVC controller serving the main electricity bill calculator page and PDF export.
 */
@Controller
public class BillPageController {

    private final BillCalculatorService billCalculatorService;
    private final TariffCatalogService tariffCatalogService;
    private final BillPdfService billPdfService;

    public BillPageController(
            BillCalculatorService billCalculatorService,
            TariffCatalogService tariffCatalogService,
            BillPdfService billPdfService) {
        this.billCalculatorService = billCalculatorService;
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

    @GetMapping("/")
    public String home(Model model) {
        BillForm form = new BillForm();
        form.setStateId(tariffCatalogService.defaultStateId());
        model.addAttribute("billForm", form);
        addSelectedPreset(model, form.getStateId());
        return "index";
    }

    @GetMapping("/calculate")
    public String redirectCalculateGet() {
        return "redirect:/";
    }

    @PostMapping("/calculate")
    public String calculate(
            @Valid @ModelAttribute("billForm") BillForm billForm,
            BindingResult bindingResult,
            Model model) {
        addSelectedPreset(model, billForm.getStateId());
        Bill bill = computeBillIfValid(billForm, bindingResult);
        if (bill != null) {
            model.addAttribute("bill", bill);
        }
        return "index";
    }

    @PostMapping("/bill/pdf")
    public ResponseEntity<byte[]> downloadPdf(
            @Valid @ModelAttribute("billForm") BillForm billForm,
            BindingResult bindingResult) {
        Bill bill = computeBillIfValid(billForm, bindingResult);
        if (bill == null) {
            return ResponseEntity.badRequest().build();
        }
        byte[] pdfBytes = billPdfService.renderPdf(bill);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"electricity-bill.pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    private Bill computeBillIfValid(BillForm billForm, BindingResult bindingResult) {
        boolean isCustom = "custom".equalsIgnoreCase(billForm.getStateId());
        TouUnits touUnits = null;

        if (billForm.isUseTou()) {
            if (!billForm.getCategory().supportsTou()) {
                bindingResult.rejectValue("useTou", "validation.tou.category",
                        "Time-of-Day billing is only available for Commercial and Small Industry categories.");
            } else {
                int p = billForm.getPeakUnits() == null ? 0 : billForm.getPeakUnits();
                int n = billForm.getNormalUnits() == null ? 0 : billForm.getNormalUnits();
                int o = billForm.getOffPeakUnits() == null ? 0 : billForm.getOffPeakUnits();
                if (p + n + o > BillCalculatorService.MAX_UNITS) {
                    bindingResult.rejectValue("units", "validation.units.max",
                            "Total units across Time-of-Day periods must not exceed 100000.");
                } else {
                    touUnits = new TouUnits(p, n, o);
                }
            }
        } else if (billForm.getUnits() == null) {
            bindingResult.rejectValue("units", "validation.units.required",
                    "Please enter the units consumed (0 to 100000).");
        }

        if (bindingResult.hasErrors()) {
            return null;
        }

        try {
            CategoryTariff customTariff = isCustom ? billForm.toCustomTariff() : null;
            int units = touUnits != null ? touUnits.totalUnits() : billForm.getUnits();
            return billCalculatorService.calculate(new BillCalculationInput(
                    billForm.getStateId(),
                    billForm.getCategory(),
                    units,
                    billForm.getSanctionedLoadKw(),
                    billForm.getBillingPeriod(),
                    touUnits,
                    customTariff));
        } catch (IllegalArgumentException ex) {
            bindingResult.reject("calculation.error", ex.getMessage());
            return null;
        }
    }

    private void addSelectedPreset(Model model, String stateId) {
        String resolved = (stateId == null || stateId.isBlank() || "custom".equalsIgnoreCase(stateId))
                ? tariffCatalogService.defaultStateId()
                : stateId;
        try {
            model.addAttribute("selectedPreset", tariffCatalogService.getState(resolved));
        } catch (IllegalArgumentException ex) {
            model.addAttribute("selectedPreset", tariffCatalogService.getState(tariffCatalogService.defaultStateId()));
        }
    }
}
