package com.example.billcalculator.service;

import com.example.billcalculator.model.Bill;
import com.example.billcalculator.model.BillCalculationInput;
import com.example.billcalculator.model.BillingPeriod;
import com.example.billcalculator.model.ConsumerCategory;
import com.example.billcalculator.model.ReverseEstimate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Service;

/**
 * Finds approximate kWh consumption for a given target bill amount using binary search.
 */
@Service
public class ReverseBillService {

    private static final BigDecimal MAX_TARGET_BILL = new BigDecimal("5000000.00");

    private final BillCalculatorService billCalculatorService;

    public ReverseBillService(BillCalculatorService billCalculatorService) {
        this.billCalculatorService = billCalculatorService;
    }

    public ReverseEstimate estimateUnitsForBill(
            String stateId,
            ConsumerCategory category,
            BigDecimal sanctionedLoadKw,
            BillingPeriod billingPeriod,
            BigDecimal targetBill) {
        if (targetBill == null || targetBill.signum() < 0 || targetBill.compareTo(MAX_TARGET_BILL) > 0) {
            throw new IllegalArgumentException("Target bill must be between 0 and 5,000,000.");
        }

        BigDecimal target = targetBill.setScale(2, RoundingMode.HALF_UP);
        Bill minBill = calculateAt(stateId, category, sanctionedLoadKw, billingPeriod, 0);
        if (target.compareTo(minBill.totalBill()) <= 0) {
            return new ReverseEstimate(
                    target,
                    0,
                    minBill,
                    "Target bill is at or below the minimum fixed/meter charge ("
                            + minBill.currency() + " " + minBill.totalBill() + ").");
        }

        Bill maxBill = calculateAt(stateId, category, sanctionedLoadKw, billingPeriod, BillCalculatorService.MAX_UNITS);
        if (target.compareTo(maxBill.totalBill()) >= 0) {
            return new ReverseEstimate(
                    target,
                    BillCalculatorService.MAX_UNITS,
                    maxBill,
                    "Target bill exceeds the 100,000 kWh calculation limit.");
        }

        int low = 0;
        int high = BillCalculatorService.MAX_UNITS;
        int bestUnits = 0;
        Bill bestBill = minBill;
        BigDecimal bestDiff = minBill.totalBill().subtract(target).abs();

        while (low <= high) {
            int mid = (low + high) >>> 1;
            Bill midBill = calculateAt(stateId, category, sanctionedLoadKw, billingPeriod, mid);
            BigDecimal diff = midBill.totalBill().subtract(target).abs();
            if (diff.compareTo(bestDiff) < 0) {
                bestDiff = diff;
                bestUnits = mid;
                bestBill = midBill;
            }
            int cmp = midBill.totalBill().compareTo(target);
            if (cmp == 0) {
                break;
            }
            if (cmp < 0) {
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }

        String note = bestDiff.compareTo(new BigDecimal("15.00")) > 0
                ? "Closest match shown (tariff subsidies or rounding create a step jump near this bill amount)."
                : "Approximate consumption matched within " + bestBill.currency() + " " + bestDiff + ".";

        return new ReverseEstimate(target, bestUnits, bestBill, note);
    }

    private Bill calculateAt(
            String stateId,
            ConsumerCategory category,
            BigDecimal sanctionedLoadKw,
            BillingPeriod billingPeriod,
            int units) {
        return billCalculatorService.calculate(new BillCalculationInput(
                stateId, category, units, sanctionedLoadKw, billingPeriod, null, null));
    }
}
