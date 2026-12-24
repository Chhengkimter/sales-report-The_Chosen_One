package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.BranchSummary;
import edu.itc.salesreport.model.PaymentMethod;
import edu.itc.salesreport.model.ProductTotal;
import edu.itc.salesreport.model.SaleTransaction;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Mutable and NOT thread-safe: confine one instance to one thread. */
public final class BranchAccumulator {
    private BigDecimal revenue = BigDecimal.ZERO;
    private BigDecimal discounts = BigDecimal.ZERO;
    private final Set<String> receipts = new HashSet<>();
    private final Map<String, BigDecimal> byCategory = new TreeMap<>();
    private final Map<String, ProductTotal> byProduct = new HashMap<>();
    private final Map<PaymentMethod, BigDecimal> byPayment =
            new EnumMap<>(PaymentMethod.class);
    private final Map<LocalDate, BigDecimal> byDay = new TreeMap<>();

    public void add(SaleTransaction t) {
        BigDecimal r = t.revenue();
        revenue = revenue.add(r);
        discounts = discounts.add(t.discount());
        // Lab-06: receipt numbers restart every day, so add the date
        receipts.add(t.date() + "/" + t.receiptNo());
        byCategory.merge(t.category(), r, BigDecimal::add);
        byPayment.merge(t.paymentMethod(), r, BigDecimal::add);
        byDay.merge(t.date(), r, BigDecimal::add);
        byProduct.merge(t.sku(),
                new ProductTotal(t.sku(), t.productName(), r, t.quantity()),
                BranchAccumulator::sum);
    }

    public BranchAccumulator merge(BranchAccumulator o) {
        revenue = revenue.add(o.revenue);
        discounts = discounts.add(o.discounts);
        receipts.addAll(o.receipts);
        o.byCategory.forEach((k, v) -> byCategory.merge(k, v, BigDecimal::add));
        o.byPayment.forEach((k, v) -> byPayment.merge(k, v, BigDecimal::add));
        o.byDay.forEach((k, v) -> byDay.merge(k, v, BigDecimal::add));
        o.byProduct.forEach((k, v) ->
                byProduct.merge(k, v, BranchAccumulator::sum));
        return this;
    }

    private static ProductTotal sum(ProductTotal a, ProductTotal b) {
        return new ProductTotal(a.sku(), a.productName(),
                a.revenue().add(b.revenue()), a.quantity() + b.quantity());
    }

    public Map<LocalDate, BigDecimal> dailyRevenue() {
        return Map.copyOf(byDay);
    }

    public BranchSummary toSummary(String branch) {
        List<ProductTotal> top = byProduct.values().stream()
                .sorted(Comparator.comparing(ProductTotal::revenue)
                        .reversed()
                        .thenComparing(ProductTotal::sku))
                .limit(10)
                .toList();
        return new BranchSummary(branch, revenue, discounts, receipts.size(),
                Map.copyOf(byCategory), top, Map.copyOf(byPayment));
    }
}