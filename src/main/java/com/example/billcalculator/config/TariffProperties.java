package com.example.billcalculator.config;

import com.example.billcalculator.model.CategoryTariff;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.FixedChargeType;
import com.example.billcalculator.model.PaymentLink;
import com.example.billcalculator.model.Slab;
import com.example.billcalculator.model.StatePreset;
import com.example.billcalculator.model.SubsidyRule;
import com.example.billcalculator.model.TouMultipliers;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.validation.annotation.Validated;

/**
 * Multi-state Indian tariff presets bound from YAML under {@code tariff}.
 */
@Validated
@ConfigurationProperties(prefix = "tariff")
public record TariffProperties(
        @NotBlank String currency,
        @NotBlank String defaultState,
        @NotEmpty @Valid Map<String, StatePresetProperty> states) {

    public StatePreset toStatePreset(String id) {
        StatePresetProperty prop = states.get(id);
        if (prop == null) {
            throw new IllegalArgumentException("Unknown state preset: " + id);
        }
        return prop.toStatePreset(id);
    }

    public record StatePresetProperty(
            @NotBlank String name,
            @NotBlank String label,
            @NotBlank String lastUpdated,
            @NotBlank String sourceNote,
            boolean doubleSlabsForBiMonthly,
            @NotNull @DecimalMin("0.50") BigDecimal sunlightHoursPerDay,
            @NotEmpty @Valid Map<ConsumerCategory, CategoryTariffProperty> categories,
            @Valid List<PaymentLinkProperty> paymentLinks) {

        @ConstructorBinding
        public StatePresetProperty {
        }

        public StatePresetProperty(
                String name,
                String label,
                String lastUpdated,
                String sourceNote,
                boolean doubleSlabsForBiMonthly,
                BigDecimal sunlightHoursPerDay,
                Map<ConsumerCategory, CategoryTariffProperty> categories) {
            this(name, label, lastUpdated, sourceNote, doubleSlabsForBiMonthly, sunlightHoursPerDay, categories, List.of());
        }

        public StatePreset toStatePreset(String id) {
            Map<ConsumerCategory, CategoryTariff> domainCategories = new EnumMap<>(ConsumerCategory.class);
            categories.forEach((cat, prop) -> domainCategories.put(cat, prop.toCategoryTariff()));
            List<PaymentLink> links = paymentLinks == null
                    ? List.of()
                    : paymentLinks.stream()
                            .map(l -> new PaymentLink(l.provider(), l.url(), l.note()))
                            .toList();
            return new StatePreset(
                    id,
                    name,
                    label,
                    lastUpdated,
                    sourceNote,
                    doubleSlabsForBiMonthly,
                    sunlightHoursPerDay,
                    domainCategories,
                    links);
        }
    }

    public record PaymentLinkProperty(
            @NotBlank String provider,
            @NotBlank String url,
            String note) {}

    public record CategoryTariffProperty(
            @NotNull FixedChargeType fixedChargeType,
            @NotNull @DecimalMin("0.00") BigDecimal fixedCharge,
            @NotNull BigDecimal fppcaPaisePerUnit,
            @NotNull @DecimalMin("0.00") BigDecimal dutyPercent,
            @NotNull @DecimalMin("0.00") BigDecimal meterRent,
            @NotNull @DecimalMin("0.00") BigDecimal otherCharges,
            boolean roundToNearestRupee,
            @Valid SubsidyProperty subsidy,
            @Valid TouMultipliersProperty touMultipliers,
            @NotEmpty @Valid List<SlabProperty> slabs) {

        public CategoryTariff toCategoryTariff() {
            SubsidyRule subsidyRule = subsidy == null
                    ? SubsidyRule.none()
                    : new SubsidyRule(
                            subsidy.freeUnits(),
                            subsidy.freeUnitsMaxConsumption(),
                            subsidy.flatDiscount() == null ? BigDecimal.ZERO : subsidy.flatDiscount());

            TouMultipliers tou = touMultipliers == null
                    ? TouMultipliers.standard()
                    : new TouMultipliers(touMultipliers.peak(), touMultipliers.normal(), touMultipliers.offPeak());

            List<Slab> domainSlabs = slabs.stream()
                    .map(s -> new Slab(s.name(), s.units(), s.rate()))
                    .toList();

            return new CategoryTariff(
                    fixedChargeType,
                    fixedCharge,
                    fppcaPaisePerUnit,
                    dutyPercent,
                    meterRent,
                    otherCharges,
                    roundToNearestRupee,
                    subsidyRule,
                    tou,
                    domainSlabs);
        }
    }

    public record SubsidyProperty(
            @Min(0) int freeUnits,
            @Positive Integer freeUnitsMaxConsumption,
            @DecimalMin("0.00") BigDecimal flatDiscount) {}

    public record TouMultipliersProperty(
            @NotNull @DecimalMin("0.10") BigDecimal peak,
            @NotNull @DecimalMin("0.10") BigDecimal normal,
            @NotNull @DecimalMin("0.10") BigDecimal offPeak) {}

    public record SlabProperty(
            @NotBlank String name,
            @Positive Integer units,
            @NotNull @DecimalMin("0.00") BigDecimal rate) {}
}
