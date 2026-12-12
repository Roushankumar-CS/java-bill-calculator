package com.example.billcalculator.web;

import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.CategoryTariff;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.FixedChargeType;
import com.example.billcalculator.model.Slab;
import com.example.billcalculator.model.SubsidyRule;
import com.example.billcalculator.model.TouMultipliers;
import com.example.billcalculator.service.BillCalculatorService;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Form backing object for the main Bill Calculator page, including optional ToD and Custom Tariff inputs.
 */
public class BillForm {

    private String stateId = "delhi";

    @NotNull(message = "{validation.category.required}")
    private ConsumerCategory category = ConsumerCategory.DOMESTIC;

    @NotNull(message = "{validation.period.required}")
    private BillingPeriod billingPeriod = BillingPeriod.MONTHLY;

    @NotNull(message = "{validation.load.required}")
    @DecimalMin(value = "0.10", message = "{validation.load.range}")
    @DecimalMax(value = "1000.00", message = "{validation.load.range}")
    private BigDecimal sanctionedLoadKw = new BigDecimal("2.0");

    @Min(value = 0, message = "{validation.units.min}")
    @Max(value = BillCalculatorService.MAX_UNITS, message = "{validation.units.max}")
    private Integer units;

    private boolean useTou;

    @Min(value = 0, message = "{validation.tou.nonNegative}")
    @Max(value = BillCalculatorService.MAX_UNITS, message = "{validation.units.max}")
    private Integer peakUnits = 0;

    @Min(value = 0, message = "{validation.tou.nonNegative}")
    @Max(value = BillCalculatorService.MAX_UNITS, message = "{validation.units.max}")
    private Integer normalUnits = 0;

    @Min(value = 0, message = "{validation.tou.nonNegative}")
    @Max(value = BillCalculatorService.MAX_UNITS, message = "{validation.units.max}")
    private Integer offPeakUnits = 0;

    // Custom tariff fields (only applied when stateId = "custom", never saved on server)
    private FixedChargeType customFixedChargeType = FixedChargeType.FLAT;
    private BigDecimal customFixedCharge = new BigDecimal("50.00");
    private BigDecimal customFppcaPaise = BigDecimal.ZERO;
    private BigDecimal customDutyPercent = new BigDecimal("5.00");
    private BigDecimal customMeterRent = BigDecimal.ZERO;
    private BigDecimal customOtherCharges = BigDecimal.ZERO;
    private boolean customRoundToNearestRupee;
    private Integer customFreeUnits = 0;
    private Integer customFreeUnitsMaxConsumption;
    private BigDecimal customFlatDiscount = BigDecimal.ZERO;
    private List<CustomSlabRow> customSlabs = defaultCustomSlabs();

    public static List<CustomSlabRow> defaultCustomSlabs() {
        List<CustomSlabRow> rows = new ArrayList<>();
        rows.add(new CustomSlabRow("0–100 units", 100, new BigDecimal("3.00")));
        rows.add(new CustomSlabRow("101–300 units", 200, new BigDecimal("5.50")));
        rows.add(new CustomSlabRow("Above 300 units", null, new BigDecimal("7.50")));
        return rows;
    }

    public CategoryTariff toCustomTariff() {
        List<Slab> slabs = new ArrayList<>();
        for (int i = 0; i < customSlabs.size(); i++) {
            CustomSlabRow row = customSlabs.get(i);
            if (row == null || row.getRate() == null) {
                continue;
            }
            if (row.getRate().signum() < 0) {
                throw new IllegalArgumentException("Custom slab rate cannot be negative.");
            }
            if (row.getUnits() != null && row.getUnits() <= 0) {
                throw new IllegalArgumentException("Custom slab unit cap must be greater than 0 (or leave blank for the last slab).");
            }
            String name = (row.getName() == null || row.getName().isBlank())
                    ? "Slab " + (i + 1)
                    : row.getName().trim();
            slabs.add(new Slab(name, row.getUnits(), row.getRate()));
        }
        if (slabs.isEmpty()) {
            throw new IllegalArgumentException("Custom tariff must include at least one slab.");
        }
        if (slabs.get(slabs.size() - 1).units() != null) {
            throw new IllegalArgumentException("Leave the final custom slab's unit cap blank so higher consumption is covered.");
        }

        BigDecimal fixed = nonNegativeOrZero(customFixedCharge, "Custom fixed charge");
        BigDecimal fppca = customFppcaPaise == null ? BigDecimal.ZERO : customFppcaPaise;
        BigDecimal duty = nonNegativeOrZero(customDutyPercent, "Custom electricity duty");
        BigDecimal meter = nonNegativeOrZero(customMeterRent, "Custom meter rent");
        BigDecimal other = nonNegativeOrZero(customOtherCharges, "Custom other charges");
        int freeUnits = customFreeUnits == null ? 0 : customFreeUnits;
        if (freeUnits < 0) {
            throw new IllegalArgumentException("Custom free units cannot be negative.");
        }
        if (customFreeUnitsMaxConsumption != null && customFreeUnitsMaxConsumption <= 0) {
            throw new IllegalArgumentException("Custom free-units threshold must be positive.");
        }
        BigDecimal flatDisc = nonNegativeOrZero(customFlatDiscount, "Custom flat discount");

        return new CategoryTariff(
                customFixedChargeType == null ? FixedChargeType.FLAT : customFixedChargeType,
                fixed,
                fppca,
                duty,
                meter,
                other,
                customRoundToNearestRupee,
                new SubsidyRule(freeUnits, customFreeUnitsMaxConsumption, flatDisc),
                TouMultipliers.standard(),
                slabs);
    }

    private static BigDecimal nonNegativeOrZero(BigDecimal val, String label) {
        if (val == null) {
            return BigDecimal.ZERO;
        }
        if (val.signum() < 0) {
            throw new IllegalArgumentException(label + " cannot be negative.");
        }
        return val;
    }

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

    public BillingPeriod getBillingPeriod() {
        return billingPeriod;
    }

    public void setBillingPeriod(BillingPeriod billingPeriod) {
        this.billingPeriod = billingPeriod;
    }

    public BigDecimal getSanctionedLoadKw() {
        return sanctionedLoadKw;
    }

    public void setSanctionedLoadKw(BigDecimal sanctionedLoadKw) {
        this.sanctionedLoadKw = sanctionedLoadKw;
    }

    public Integer getUnits() {
        return units;
    }

    public void setUnits(Integer units) {
        this.units = units;
    }

    public boolean isUseTou() {
        return useTou;
    }

    public void setUseTou(boolean useTou) {
        this.useTou = useTou;
    }

    public Integer getPeakUnits() {
        return peakUnits;
    }

    public void setPeakUnits(Integer peakUnits) {
        this.peakUnits = peakUnits;
    }

    public Integer getNormalUnits() {
        return normalUnits;
    }

    public void setNormalUnits(Integer normalUnits) {
        this.normalUnits = normalUnits;
    }

    public Integer getOffPeakUnits() {
        return offPeakUnits;
    }

    public void setOffPeakUnits(Integer offPeakUnits) {
        this.offPeakUnits = offPeakUnits;
    }

    public FixedChargeType getCustomFixedChargeType() {
        return customFixedChargeType;
    }

    public void setCustomFixedChargeType(FixedChargeType customFixedChargeType) {
        this.customFixedChargeType = customFixedChargeType;
    }

    public BigDecimal getCustomFixedCharge() {
        return customFixedCharge;
    }

    public void setCustomFixedCharge(BigDecimal customFixedCharge) {
        this.customFixedCharge = customFixedCharge;
    }

    public BigDecimal getCustomFppcaPaise() {
        return customFppcaPaise;
    }

    public void setCustomFppcaPaise(BigDecimal customFppcaPaise) {
        this.customFppcaPaise = customFppcaPaise;
    }

    public BigDecimal getCustomDutyPercent() {
        return customDutyPercent;
    }

    public void setCustomDutyPercent(BigDecimal customDutyPercent) {
        this.customDutyPercent = customDutyPercent;
    }

    public BigDecimal getCustomMeterRent() {
        return customMeterRent;
    }

    public void setCustomMeterRent(BigDecimal customMeterRent) {
        this.customMeterRent = customMeterRent;
    }

    public BigDecimal getCustomOtherCharges() {
        return customOtherCharges;
    }

    public void setCustomOtherCharges(BigDecimal customOtherCharges) {
        this.customOtherCharges = customOtherCharges;
    }

    public boolean isCustomRoundToNearestRupee() {
        return customRoundToNearestRupee;
    }

    public void setCustomRoundToNearestRupee(boolean customRoundToNearestRupee) {
        this.customRoundToNearestRupee = customRoundToNearestRupee;
    }

    public Integer getCustomFreeUnits() {
        return customFreeUnits;
    }

    public void setCustomFreeUnits(Integer customFreeUnits) {
        this.customFreeUnits = customFreeUnits;
    }

    public Integer getCustomFreeUnitsMaxConsumption() {
        return customFreeUnitsMaxConsumption;
    }

    public void setCustomFreeUnitsMaxConsumption(Integer customFreeUnitsMaxConsumption) {
        this.customFreeUnitsMaxConsumption = customFreeUnitsMaxConsumption;
    }

    public BigDecimal getCustomFlatDiscount() {
        return customFlatDiscount;
    }

    public void setCustomFlatDiscount(BigDecimal customFlatDiscount) {
        this.customFlatDiscount = customFlatDiscount;
    }

    public List<CustomSlabRow> getCustomSlabs() {
        return customSlabs;
    }

    public void setCustomSlabs(List<CustomSlabRow> customSlabs) {
        this.customSlabs = customSlabs == null ? new ArrayList<>() : customSlabs;
    }

    public static class CustomSlabRow {
        private String name;
        private Integer units;
        private BigDecimal rate;

        public CustomSlabRow() {}

        public CustomSlabRow(String name, Integer units, BigDecimal rate) {
            this.name = name;
            this.units = units;
            this.rate = rate;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public Integer getUnits() {
            return units;
        }

        public void setUnits(Integer units) {
            this.units = units;
        }

        public BigDecimal getRate() {
            return rate;
        }

        public void setRate(BigDecimal rate) {
            this.rate = rate;
        }
    }
}
