package com.example.billcalculator.service;

import com.example.billcalculator.config.TariffProperties;
import com.example.billcalculator.model.Bill;
import com.example.billcalculator.model.BillCalculationInput;
import com.example.billcalculator.model.BillLine;
import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.CategoryTariff;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.FixedChargeType;
import com.example.billcalculator.model.Slab;
import com.example.billcalculator.model.StatePreset;
import com.example.billcalculator.model.SubsidyRule;
import com.example.billcalculator.model.TouMultipliers;
import com.example.billcalculator.model.TouUnits;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Pure domain service implementing Indian electricity billing rules:
 * telescopic slabs, flat or per-kW fixed charges, FPPCA, ToD multipliers,
 * subsidies, bi-monthly scaling, electricity duty, meter rent, and rounding.
 */
@Service
public class BillCalculatorService {

    public static final int MAX_UNITS = 100_000;
    public static final BigDecimal MAX_LOAD_KW = new BigDecimal("1000.00");

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final int MONEY_SCALE = 2;

    private final TariffCatalogService tariffCatalogService;

    @Autowired
    public BillCalculatorService(TariffCatalogService tariffCatalogService) {
        this.tariffCatalogService = tariffCatalogService;
    }

    /**
     * Convenience constructor for pure unit tests using {@link TariffProperties}.
     */
    public BillCalculatorService(TariffProperties tariffProperties) {
        this(new TariffCatalogService(tariffProperties));
    }

    public Bill calculate(int units) {
        return calculate(new BillCalculationInput(
                tariffCatalogService.defaultStateId(),
                ConsumerCategory.DOMESTIC,
                units,
                BigDecimal.ONE,
                BillingPeriod.MONTHLY,
                null,
                null));
    }

    public Bill calculate(BillCalculationInput input) {
        StatePreset state = resolveState(input);
        CategoryTariff tariff = input.customTariff() != null
                ? input.customTariff()
                : state.tariffFor(input.category());

        int effectiveUnits = resolveAndValidateUnits(input);
        BigDecimal loadKw = validateLoad(input.sanctionedLoadKw(), tariff.fixedChargeType());
        BillingPeriod period = input.billingPeriod();
        int months = period.months();
        int slabScaleFactor = (period == BillingPeriod.BI_MONTHLY && state.doubleSlabsForBiMonthly()) ? 2 : 1;

        List<Slab> effectiveSlabs = scaleSlabs(tariff.slabs(), slabScaleFactor);
        SlabResult slabResult = computeSlabs(effectiveUnits, effectiveSlabs);

        BigDecimal grossEnergyCharge = applyTouIfPresent(
                slabResult.energyCharge(), effectiveUnits, input.category(), tariff.touMultipliers(), input.touUnits());
        BigDecimal touAdjustment = money(grossEnergyCharge.subtract(slabResult.energyCharge()));

        FreeUnitResult freeUnitResult = computeFreeUnitsSubsidy(
                effectiveUnits, grossEnergyCharge, slabResult.energyCharge(), tariff.subsidy(), effectiveSlabs, slabScaleFactor);

        BigDecimal netEnergyCharge = money(grossEnergyCharge.subtract(freeUnitResult.discount())).max(ZERO_MONEY);
        BigDecimal fixedCharge = computeFixedCharge(tariff, loadKw, months);
        BigDecimal fppcaCharge = computeFppca(effectiveUnits, tariff.fppcaPaisePerUnit());
        BigDecimal electricityDuty = computeDuty(netEnergyCharge, tariff.dutyPercent());
        BigDecimal meterRent = money(tariff.meterRent().multiply(BigDecimal.valueOf(months)));
        BigDecimal otherCharges = money(tariff.otherCharges().multiply(BigDecimal.valueOf(months)));

        BigDecimal beforeFlatSubsidy = netEnergyCharge
                .add(fixedCharge)
                .add(fppcaCharge)
                .add(electricityDuty)
                .add(meterRent)
                .add(otherCharges)
                .max(ZERO_MONEY);

        BigDecimal configuredFlat = money(tariff.subsidy().flatDiscount().multiply(BigDecimal.valueOf(months)));
        BigDecimal appliedFlatDiscount = configuredFlat.min(beforeFlatSubsidy);
        BigDecimal subtotalBeforeRounding = money(beforeFlatSubsidy.subtract(appliedFlatDiscount));
        BigDecimal totalSubsidyDiscount = money(freeUnitResult.discount().add(appliedFlatDiscount));

        BigDecimal totalBill = tariff.roundToNearestRupee()
                ? subtotalBeforeRounding.setScale(0, RoundingMode.HALF_UP).setScale(MONEY_SCALE, RoundingMode.HALF_UP)
                : subtotalBeforeRounding;
        BigDecimal roundingAdjustment = money(totalBill.subtract(subtotalBeforeRounding));
        BigDecimal effectiveRate = effectiveUnits > 0
                ? totalBill.divide(BigDecimal.valueOf(effectiveUnits), MONEY_SCALE, RoundingMode.HALF_UP)
                : ZERO_MONEY;

        String explanation = buildExplanation(
                effectiveUnits,
                slabResult.lines(),
                fixedCharge,
                fppcaCharge,
                touAdjustment,
                totalSubsidyDiscount,
                totalBill,
                tariffCatalogService.currency());

        return new Bill(
                state.id(),
                state.name(),
                state.label(),
                state.lastUpdated(),
                state.sourceNote(),
                input.category(),
                period,
                loadKw.setScale(2, RoundingMode.HALF_UP),
                effectiveUnits,
                tariffCatalogService.currency(),
                slabResult.lines(),
                slabResult.energyCharge(),
                touAdjustment,
                grossEnergyCharge,
                freeUnitResult.freeUnitsApplied(),
                totalSubsidyDiscount,
                netEnergyCharge,
                fixedCharge,
                money(tariff.fppcaPaisePerUnit()),
                fppcaCharge,
                money(tariff.dutyPercent()),
                electricityDuty,
                meterRent,
                otherCharges,
                subtotalBeforeRounding,
                roundingAdjustment,
                totalBill,
                effectiveRate,
                explanation);
    }

    private StatePreset resolveState(BillCalculationInput input) {
        if (input.customTariff() != null) {
            return new StatePreset(
                    "custom",
                    "Custom Tariff",
                    "Custom user-entered tariff (active for this calculation only)",
                    "Session only",
                    "Entered manually in browser",
                    false,
                    new BigDecimal("5.0"),
                    java.util.Map.of(input.category(), input.customTariff()));
        }
        return tariffCatalogService.getState(input.stateId());
    }

    private static int resolveAndValidateUnits(BillCalculationInput input) {
        int units = input.units();
        if (input.touUnits() != null) {
            if (!input.category().supportsTou()) {
                throw new IllegalArgumentException(
                        "Time-of-Day billing is only available for Commercial and Small Industry categories.");
            }
            units = input.touUnits().totalUnits();
        }
        if (units < 0 || units > MAX_UNITS) {
            throw new IllegalArgumentException("Units must be between 0 and " + MAX_UNITS + ".");
        }
        return units;
    }

    private static BigDecimal validateLoad(BigDecimal sanctionedLoadKw, FixedChargeType type) {
        if (sanctionedLoadKw.signum() < 0 || sanctionedLoadKw.compareTo(MAX_LOAD_KW) > 0) {
            throw new IllegalArgumentException("Sanctioned load must be between 0 and " + MAX_LOAD_KW + " kW.");
        }
        if (type == FixedChargeType.PER_KW && sanctionedLoadKw.signum() <= 0) {
            throw new IllegalArgumentException("Sanctioned load must be greater than 0 kW for per-kW fixed charges.");
        }
        return sanctionedLoadKw;
    }

    private static List<Slab> scaleSlabs(List<Slab> slabs, int factor) {
        if (factor == 1) {
            return slabs;
        }
        return slabs.stream()
                .map(s -> new Slab(
                        s.name(),
                        s.units() == null ? null : s.units() * factor,
                        s.rate()))
                .toList();
    }

    private static SlabResult computeSlabs(int units, List<Slab> slabs) {
        List<BillLine> lines = new ArrayList<>();
        BigDecimal energyCharge = ZERO_MONEY;
        int remaining = units;

        for (Slab slab : slabs) {
            if (remaining == 0) {
                break;
            }
            int slabUnits = slab.units() == null ? remaining : Math.min(remaining, slab.units());
            BigDecimal rate = money(slab.rate());
            BigDecimal amount = money(rate.multiply(BigDecimal.valueOf(slabUnits)));
            lines.add(new BillLine(slab.name(), slabUnits, rate, amount));
            energyCharge = energyCharge.add(amount);
            remaining -= slabUnits;
        }

        if (remaining > 0) {
            throw new IllegalStateException("Configured tariff slabs do not cover " + units + " units.");
        }
        return new SlabResult(lines, money(energyCharge));
    }

    private static BigDecimal applyTouIfPresent(
            BigDecimal baseEnergyCharge,
            int totalUnits,
            ConsumerCategory category,
            TouMultipliers multipliers,
            TouUnits touUnits) {
        if (touUnits == null || !category.supportsTou() || totalUnits == 0) {
            return baseEnergyCharge;
        }
        BigDecimal weightedUnits = BigDecimal.valueOf(touUnits.peakUnits()).multiply(multipliers.peak())
                .add(BigDecimal.valueOf(touUnits.normalUnits()).multiply(multipliers.normal()))
                .add(BigDecimal.valueOf(touUnits.offPeakUnits()).multiply(multipliers.offPeak()));

        return baseEnergyCharge
                .multiply(weightedUnits)
                .divide(BigDecimal.valueOf(totalUnits), MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private static FreeUnitResult computeFreeUnitsSubsidy(
            int totalUnits,
            BigDecimal grossEnergyCharge,
            BigDecimal baseEnergyCharge,
            SubsidyRule subsidy,
            List<Slab> slabs,
            int slabScaleFactor) {
        if (subsidy.freeUnits() <= 0 || totalUnits == 0) {
            return new FreeUnitResult(0, ZERO_MONEY);
        }
        int effectiveFreeCap = subsidy.freeUnits() * slabScaleFactor;
        Integer effectiveMaxLimit = subsidy.freeUnitsMaxConsumption() == null
                ? null
                : subsidy.freeUnitsMaxConsumption() * slabScaleFactor;

        if (effectiveMaxLimit != null && totalUnits > effectiveMaxLimit) {
            return new FreeUnitResult(0, ZERO_MONEY);
        }

        int freeUnits = Math.min(totalUnits, effectiveFreeCap);
        BigDecimal freeSlabCost = computeSlabs(freeUnits, slabs).energyCharge();
        if (baseEnergyCharge.signum() > 0 && grossEnergyCharge.compareTo(baseEnergyCharge) != 0) {
            freeSlabCost = freeSlabCost
                    .multiply(grossEnergyCharge)
                    .divide(baseEnergyCharge, MONEY_SCALE, RoundingMode.HALF_UP);
        }
        return new FreeUnitResult(freeUnits, money(freeSlabCost).min(grossEnergyCharge));
    }

    private static BigDecimal computeFixedCharge(CategoryTariff tariff, BigDecimal loadKw, int months) {
        BigDecimal monthlyBase = tariff.fixedChargeType() == FixedChargeType.PER_KW
                ? tariff.fixedCharge().multiply(loadKw)
                : tariff.fixedCharge();
        return money(monthlyBase.multiply(BigDecimal.valueOf(months)));
    }

    private static BigDecimal computeFppca(int units, BigDecimal fppcaPaisePerUnit) {
        if (units == 0 || fppcaPaisePerUnit.signum() == 0) {
            return ZERO_MONEY;
        }
        return BigDecimal.valueOf(units)
                .multiply(fppcaPaisePerUnit)
                .divide(ONE_HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal computeDuty(BigDecimal netEnergyCharge, BigDecimal dutyPercent) {
        if (netEnergyCharge.signum() <= 0 || dutyPercent.signum() <= 0) {
            return ZERO_MONEY;
        }
        return netEnergyCharge
                .multiply(dutyPercent)
                .divide(ONE_HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private static String buildExplanation(
            int units,
            List<BillLine> lines,
            BigDecimal fixedCharge,
            BigDecimal fppcaCharge,
            BigDecimal touAdjustment,
            BigDecimal subsidyDiscount,
            BigDecimal totalBill,
            String currency) {
        if (units == 0) {
            return "No units were consumed, so your bill consists of fixed/minimum charges ("
                    + currency + " " + fixedCharge + ").";
        }
        BillLine topLine = lines.stream()
                .max(Comparator.comparing(BillLine::amount))
                .orElse(null);

        StringBuilder sb = new StringBuilder();
        if (topLine != null) {
            sb.append("Your largest energy cost is the \"")
                    .append(topLine.slabName())
                    .append("\" slab (")
                    .append(topLine.units())
                    .append(" units at ")
                    .append(currency)
                    .append(" ")
                    .append(topLine.rate())
                    .append("/unit = ")
                    .append(currency)
                    .append(" ")
                    .append(topLine.amount())
                    .append("). ");
        }
        if (fixedCharge.signum() > 0) {
            sb.append("Fixed/demand charge adds ")
                    .append(currency).append(" ").append(fixedCharge).append(". ");
        }
        if (fppcaCharge.signum() > 0) {
            sb.append("FPPCA fuel adjustment adds ")
                    .append(currency).append(" ").append(fppcaCharge).append(". ");
        } else if (fppcaCharge.signum() < 0) {
            sb.append("Negative FPPCA adjustment reduces your bill by ")
                    .append(currency).append(" ").append(fppcaCharge.abs()).append(". ");
        }
        if (touAdjustment.signum() > 0) {
            sb.append("Peak Time-of-Day usage added ")
                    .append(currency).append(" ").append(touAdjustment).append(". ");
        } else if (touAdjustment.signum() < 0) {
            sb.append("Off-peak Time-of-Day usage saved ")
                    .append(currency).append(" ").append(touAdjustment.abs()).append(". ");
        }
        if (subsidyDiscount.signum() > 0) {
            sb.append("Subsidy reduced the bill by ")
                    .append(currency).append(" ").append(subsidyDiscount).append(". ");
        }
        if (totalBill.signum() == 0) {
            sb.append("Subsidies covered the full bill.");
        }
        return sb.toString().trim();
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private record SlabResult(List<BillLine> lines, BigDecimal energyCharge) {}

    private record FreeUnitResult(int freeUnitsApplied, BigDecimal discount) {}
}
