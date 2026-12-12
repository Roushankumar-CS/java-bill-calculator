package com.example.billcalculator.web;

import com.example.billcalculator.config.ToolkitProperties;
import com.example.billcalculator.model.ApplianceEstimate;
import com.example.billcalculator.model.ApplianceUsageInput;
import com.example.billcalculator.model.Bill;
import com.example.billcalculator.model.BillCalculationInput;
import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.ReverseEstimate;
import com.example.billcalculator.model.SolarEstimate;
import com.example.billcalculator.model.StatePreset;
import com.example.billcalculator.service.ApplianceEstimatorService;
import com.example.billcalculator.service.BillCalculatorService;
import com.example.billcalculator.service.ReverseBillService;
import com.example.billcalculator.service.SolarEstimatorService;
import com.example.billcalculator.service.StateComparisonService;
import com.example.billcalculator.service.TariffCatalogService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Controller for the 6 additional toolkit pages:
 * Appliances, Reverse Calculator, Savings Planner, Solar Estimator, State Comparison, Slab Visualizer.
 */
@Controller
public class ToolsPageController {

    private final TariffCatalogService tariffCatalogService;
    private final ToolkitProperties toolkitProperties;
    private final BillCalculatorService billCalculatorService;
    private final ApplianceEstimatorService applianceEstimatorService;
    private final ReverseBillService reverseBillService;
    private final SolarEstimatorService solarEstimatorService;
    private final StateComparisonService stateComparisonService;

    public ToolsPageController(
            TariffCatalogService tariffCatalogService,
            ToolkitProperties toolkitProperties,
            BillCalculatorService billCalculatorService,
            ApplianceEstimatorService applianceEstimatorService,
            ReverseBillService reverseBillService,
            SolarEstimatorService solarEstimatorService,
            StateComparisonService stateComparisonService) {
        this.tariffCatalogService = tariffCatalogService;
        this.toolkitProperties = toolkitProperties;
        this.billCalculatorService = billCalculatorService;
        this.applianceEstimatorService = applianceEstimatorService;
        this.reverseBillService = reverseBillService;
        this.solarEstimatorService = solarEstimatorService;
        this.stateComparisonService = stateComparisonService;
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

    // 2. Appliance Estimator
    @GetMapping("/appliances")
    public String appliancesPage(Model model) {
        ApplianceForm form = new ApplianceForm();
        form.setStateId(tariffCatalogService.defaultStateId());
        form.setRows(applianceEstimatorService.defaultAppliances().stream()
                .map(ApplianceRowForm::fromDomain)
                .toList());
        model.addAttribute("applianceForm", form);
        return "appliances";
    }

    @PostMapping("/appliances")
    public String estimateAppliances(@ModelAttribute("applianceForm") ApplianceForm form, Model model) {
        try {
            List<ApplianceUsageInput> items = form.getRows().stream()
                    .map(ApplianceRowForm::toDomain)
                    .toList();
            ApplianceEstimate estimate = applianceEstimatorService.estimate(
                    form.getStateId(), form.getCategory(), form.getSanctionedLoadKw(), items);
            model.addAttribute("estimate", estimate);
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        return "appliances";
    }

    // 3. Reverse Bill Calculator
    @GetMapping("/reverse")
    public String reversePage(
            @RequestParam(required = false) String stateId,
            @RequestParam(defaultValue = "DOMESTIC") ConsumerCategory category,
            @RequestParam(defaultValue = "2.0") BigDecimal sanctionedLoadKw,
            @RequestParam(defaultValue = "MONTHLY") BillingPeriod billingPeriod,
            @RequestParam(required = false) BigDecimal targetBill,
            Model model) {
        String state = resolveState(stateId);
        model.addAttribute("stateId", state);
        model.addAttribute("category", category);
        model.addAttribute("sanctionedLoadKw", sanctionedLoadKw);
        model.addAttribute("billingPeriod", billingPeriod);
        model.addAttribute("targetBill", targetBill);

        if (targetBill != null) {
            try {
                ReverseEstimate result = reverseBillService.estimateUnitsForBill(
                        state, category, sanctionedLoadKw, billingPeriod, targetBill);
                model.addAttribute("reverseResult", result);
            } catch (IllegalArgumentException ex) {
                model.addAttribute("errorMessage", ex.getMessage());
            }
        }
        return "reverse";
    }

    // 4. Savings Planner
    @GetMapping("/savings")
    public String savingsPage(
            @RequestParam(required = false) String stateId,
            @RequestParam(defaultValue = "DOMESTIC") ConsumerCategory category,
            @RequestParam(defaultValue = "2.0") BigDecimal sanctionedLoadKw,
            @RequestParam(defaultValue = "350") Integer currentUnits,
            @RequestParam(required = false) BigDecimal targetBill,
            Model model) {
        String state = resolveState(stateId);
        model.addAttribute("stateId", state);
        model.addAttribute("category", category);
        model.addAttribute("sanctionedLoadKw", sanctionedLoadKw);
        model.addAttribute("currentUnits", currentUnits);
        model.addAttribute("targetBill", targetBill);

        try {
            if (currentUnits == null || currentUnits < 0 || currentUnits > BillCalculatorService.MAX_UNITS) {
                throw new IllegalArgumentException("Current units must be between 0 and 100000.");
            }
            Bill currentBill = billCalculatorService.calculate(new BillCalculationInput(
                    state, category, currentUnits, sanctionedLoadKw, BillingPeriod.MONTHLY, null, null));
            model.addAttribute("currentBill", currentBill);

            BigDecimal effectiveTarget = targetBill != null
                    ? targetBill
                    : currentBill.totalBill().multiply(new BigDecimal("0.80")).setScale(2, RoundingMode.HALF_UP);
            model.addAttribute("targetBill", effectiveTarget);

            ReverseEstimate targetEstimate = reverseBillService.estimateUnitsForBill(
                    state, category, sanctionedLoadKw, BillingPeriod.MONTHLY, effectiveTarget);
            int unitsToCut = Math.max(0, currentUnits - targetEstimate.estimatedUnits());
            BigDecimal expectedSavings = currentBill.totalBill()
                    .subtract(targetEstimate.billAtEstimatedUnits().totalBill())
                    .max(BigDecimal.ZERO);

            model.addAttribute("targetEstimate", targetEstimate);
            model.addAttribute("unitsToCut", unitsToCut);
            model.addAttribute("expectedSavings", expectedSavings);

            List<SavingsTip> tips = new ArrayList<>();
            for (ToolkitProperties.ApplianceDefault app : toolkitProperties.appliances()) {
                int monthlySavedPerHour = BigDecimal.valueOf(app.watts())
                        .multiply(BigDecimal.valueOf(30))
                        .divide(BigDecimal.valueOf(1000), 0, RoundingMode.HALF_UP)
                        .intValue();
                if (monthlySavedPerHour <= 0) {
                    continue;
                }
                int reducedUnits = Math.max(0, currentUnits - monthlySavedPerHour);
                Bill afterCut = billCalculatorService.calculate(new BillCalculationInput(
                        state, category, reducedUnits, sanctionedLoadKw, BillingPeriod.MONTHLY, null, null));
                BigDecimal rsSaved = currentBill.totalBill().subtract(afterCut.totalBill()).max(BigDecimal.ZERO);
                tips.add(new SavingsTip(app.id(), app.name(), app.watts(), monthlySavedPerHour, rsSaved));
            }
            model.addAttribute("savingsTips", tips);
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        return "savings";
    }

    // 5. Solar Estimator
    @GetMapping("/solar")
    public String solarPage(
            @RequestParam(required = false) String stateId,
            @RequestParam(defaultValue = "3.0") BigDecimal rooftopKw,
            @RequestParam(required = false) BigDecimal sunlightHours,
            @RequestParam(required = false) BigDecimal systemCostPerKw,
            @RequestParam(required = false) Integer monthlyConsumption,
            Model model) {
        String state = resolveState(stateId);
        StatePreset preset = tariffCatalogService.getState(state);
        BigDecimal resolvedSun = sunlightHours != null ? sunlightHours : preset.sunlightHoursPerDay();
        BigDecimal resolvedCost = systemCostPerKw != null
                ? systemCostPerKw
                : toolkitProperties.solar().systemCostPerKw();

        model.addAttribute("stateId", state);
        model.addAttribute("rooftopKw", rooftopKw);
        model.addAttribute("sunlightHours", resolvedSun);
        model.addAttribute("systemCostPerKw", resolvedCost);
        model.addAttribute("monthlyConsumption", monthlyConsumption);

        try {
            SolarEstimate solar = solarEstimatorService.estimate(
                    state, rooftopKw, resolvedSun, resolvedCost, monthlyConsumption);
            model.addAttribute("solarEstimate", solar);
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        return "solar";
    }

    // 6. State Comparison
    @GetMapping("/compare")
    public String comparePage(
            @RequestParam(defaultValue = "250") Integer units,
            @RequestParam(defaultValue = "DOMESTIC") ConsumerCategory category,
            @RequestParam(defaultValue = "2.0") BigDecimal sanctionedLoadKw,
            @RequestParam(defaultValue = "MONTHLY") BillingPeriod billingPeriod,
            Model model) {
        model.addAttribute("units", units);
        model.addAttribute("category", category);
        model.addAttribute("sanctionedLoadKw", sanctionedLoadKw);
        model.addAttribute("billingPeriod", billingPeriod);

        try {
            if (units == null || units < 0 || units > BillCalculatorService.MAX_UNITS) {
                throw new IllegalArgumentException("Units must be between 0 and 100000.");
            }
            model.addAttribute("rows",
                    stateComparisonService.compareStates(units, category, sanctionedLoadKw, billingPeriod));
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        return "compare";
    }

    // 7. Slab Visualizer
    @GetMapping("/visualizer")
    public String visualizerPage(
            @RequestParam(required = false) String stateId,
            @RequestParam(defaultValue = "DOMESTIC") ConsumerCategory category,
            @RequestParam(defaultValue = "2.0") BigDecimal sanctionedLoadKw,
            @RequestParam(defaultValue = "MONTHLY") BillingPeriod billingPeriod,
            Model model) {
        String state = resolveState(stateId);
        model.addAttribute("stateId", state);
        model.addAttribute("category", category);
        model.addAttribute("sanctionedLoadKw", sanctionedLoadKw);
        model.addAttribute("billingPeriod", billingPeriod);

        try {
            StateComparisonService.SlabCurve curve = stateComparisonService.buildSlabCurve(
                    state, category, sanctionedLoadKw, billingPeriod);
            model.addAttribute("curve", curve);
            model.addAttribute("selectedTariff", curve.state().tariffFor(category));
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        return "visualizer";
    }

    @GetMapping("/about")
    public String aboutPage() {
        return "about";
    }

    private String resolveState(String stateId) {
        if (stateId == null || stateId.isBlank() || "custom".equalsIgnoreCase(stateId)) {
            return tariffCatalogService.defaultStateId();
        }
        return stateId;
    }

    public record SavingsTip(
            String id,
            String name,
            int watts,
            int kwhPerHourCutPerDay,
            BigDecimal rsSavedPerMonth) {}

    public static class ApplianceForm {
        private String stateId = "delhi";
        private ConsumerCategory category = ConsumerCategory.DOMESTIC;
        private BigDecimal sanctionedLoadKw = new BigDecimal("2.0");
        private List<ApplianceRowForm> rows = new ArrayList<>();

        public String getStateId() {
            return stateId;
        }

        public void setStateId(String stateId) {
            this.stateId = stateId;
        }

        public ConsumerCategory getCategory() {
            return category;
        }

        public void setCategory(ConsumerCategory category) {
            this.category = category;
        }

        public BigDecimal getSanctionedLoadKw() {
            return sanctionedLoadKw;
        }

        public void setSanctionedLoadKw(BigDecimal sanctionedLoadKw) {
            this.sanctionedLoadKw = sanctionedLoadKw;
        }

        public List<ApplianceRowForm> getRows() {
            return rows;
        }

        public void setRows(List<ApplianceRowForm> rows) {
            this.rows = rows == null ? new ArrayList<>() : rows;
        }
    }

    public static class ApplianceRowForm {
        private String id;
        private String name;
        private int watts;
        private BigDecimal hoursPerDay = BigDecimal.ZERO;
        private int quantity;

        public static ApplianceRowForm fromDomain(ApplianceUsageInput d) {
            ApplianceRowForm f = new ApplianceRowForm();
            f.id = d.id();
            f.name = d.name();
            f.watts = d.watts();
            f.hoursPerDay = d.hoursPerDay();
            f.quantity = d.quantity();
            return f;
        }

        public ApplianceUsageInput toDomain() {
            return new ApplianceUsageInput(id, name, watts, hoursPerDay == null ? BigDecimal.ZERO : hoursPerDay, quantity);
        }

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public int getWatts() {
            return watts;
        }

        public void setWatts(int watts) {
            this.watts = watts;
        }

        public BigDecimal getHoursPerDay() {
            return hoursPerDay;
        }

        public void setHoursPerDay(BigDecimal hoursPerDay) {
            this.hoursPerDay = hoursPerDay;
        }

        public int getQuantity() {
            return quantity;
        }

        public void setQuantity(int quantity) {
            this.quantity = quantity;
        }
    }
}
