package com.example.billcalculator.service;

import com.example.billcalculator.model.Bill;
import com.example.billcalculator.model.BillCalculationInput;
import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.CategoryTariff;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.Slab;
import com.example.billcalculator.model.StateComparisonRow;
import com.example.billcalculator.model.StatePreset;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.stereotype.Service;

/**
 * Generates cross-state bill rankings and slab-curve data points for charts.
 */
@Service
public class StateComparisonService {

    private final TariffCatalogService tariffCatalogService;
    private final BillCalculatorService billCalculatorService;

    public StateComparisonService(
            TariffCatalogService tariffCatalogService,
            BillCalculatorService billCalculatorService) {
        this.tariffCatalogService = tariffCatalogService;
        this.billCalculatorService = billCalculatorService;
    }

    public List<StateComparisonRow> compareStates(
            int units,
            ConsumerCategory category,
            BigDecimal sanctionedLoadKw,
            BillingPeriod billingPeriod) {
        List<Bill> bills = tariffCatalogService.allStates().stream()
                .map(state -> billCalculatorService.calculate(new BillCalculationInput(
                        state.id(), category, units, sanctionedLoadKw, billingPeriod, null, null)))
                .sorted(Comparator.comparing(Bill::totalBill))
                .toList();

        List<StateComparisonRow> rows = new ArrayList<>();
        for (int i = 0; i < bills.size(); i++) {
            Bill bill = bills.get(i);
            rows.add(new StateComparisonRow(
                    i + 1,
                    bill.stateId(),
                    bill.stateName(),
                    bill.presetLabel(),
                    bill.totalBill(),
                    bill.effectiveRatePerUnit(),
                    bill.netEnergyCharge(),
                    bill.fixedCharge(),
                    bill.subsidyDiscount()));
        }
        return rows;
    }

    public SlabCurve buildSlabCurve(
            String stateId,
            ConsumerCategory category,
            BigDecimal sanctionedLoadKw,
            BillingPeriod billingPeriod) {
        StatePreset state = tariffCatalogService.getState(stateId);
        CategoryTariff tariff = state.tariffFor(category);

        Set<Integer> sampleUnits = new TreeSet<>();
        for (int u = 0; u <= 600; u += 25) {
            sampleUnits.add(u);
        }

        int cumulative = 0;
        int factor = (billingPeriod == BillingPeriod.BI_MONTHLY && state.doubleSlabsForBiMonthly()) ? 2 : 1;
        List<Integer> boundaries = new ArrayList<>();
        for (Slab slab : tariff.slabs()) {
            if (slab.units() != null) {
                cumulative += slab.units() * factor;
                if (cumulative <= 600) {
                    boundaries.add(cumulative);
                    sampleUnits.add(cumulative);
                    if (cumulative + 1 <= 600) {
                        sampleUnits.add(cumulative + 1);
                    }
                }
            }
        }
        if (tariff.subsidy().freeUnitsMaxConsumption() != null) {
            int subLimit = tariff.subsidy().freeUnitsMaxConsumption() * factor;
            if (subLimit <= 600) {
                boundaries.add(subLimit);
                sampleUnits.add(subLimit);
                if (subLimit + 1 <= 600) {
                    sampleUnits.add(subLimit + 1);
                }
            }
        }

        List<Integer> xUnits = new ArrayList<>(sampleUnits);
        List<BigDecimal> yTotals = new ArrayList<>();
        for (int u : xUnits) {
            Bill b = billCalculatorService.calculate(new BillCalculationInput(
                    state.id(), category, u, sanctionedLoadKw, billingPeriod, null, null));
            yTotals.add(b.totalBill());
        }

        return new SlabCurve(state, category, xUnits, yTotals, boundaries.stream().distinct().sorted().toList());
    }

    public record SlabCurve(
            StatePreset state,
            ConsumerCategory category,
            List<Integer> units,
            List<BigDecimal> totals,
            List<Integer> boundaryUnits) {}
}
