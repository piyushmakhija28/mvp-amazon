package db.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Adds V12 invoice/order-line checks when an existing database was migrated before those checks were added. */
public class V20__reconcile_legacy_invoice_and_order_item_checks extends BaseJavaMigration {

    private record CheckConstraint(String table, String name, String expression) {}

    private static final List<CheckConstraint> CHECKS = List.of(
            new CheckConstraint("order_items", "ck_order_items_taxable_nonnegative", "taxable_amount >= 0"),
            new CheckConstraint("order_items", "ck_order_items_gst_rate_range", "gst_rate_percent BETWEEN 0 AND 100"),
            new CheckConstraint("order_items", "ck_order_items_component_rates_range",
                    "cgst_rate_percent BETWEEN 0 AND 100 AND sgst_rate_percent BETWEEN 0 AND 100 "
                            + "AND igst_rate_percent BETWEEN 0 AND 100"),
            new CheckConstraint("order_items", "ck_order_items_component_tax_nonnegative",
                    "cgst_amount >= 0 AND sgst_amount >= 0 AND igst_amount >= 0"),
            new CheckConstraint("order_items", "ck_order_items_tax_components_sum",
                    "cgst_amount + sgst_amount + igst_amount = gst_amount"),
            new CheckConstraint("order_items", "ck_order_items_total_matches_taxable",
                    "line_total = taxable_amount + gst_amount"),
            new CheckConstraint("invoice_lines", "ck_invoice_lines_quantity_range", "quantity BETWEEN 1 AND 20"),
            new CheckConstraint("invoice_lines", "ck_invoice_lines_amounts_nonnegative",
                    "unit_price >= 0 AND taxable_amount >= 0 AND gst_amount >= 0 AND cgst_amount >= 0 "
                            + "AND sgst_amount >= 0 AND igst_amount >= 0 AND line_total >= 0"),
            new CheckConstraint("invoice_lines", "ck_invoice_lines_rates_range",
                    "gst_rate_percent BETWEEN 0 AND 100 AND cgst_rate_percent BETWEEN 0 AND 100 "
                            + "AND sgst_rate_percent BETWEEN 0 AND 100 AND igst_rate_percent BETWEEN 0 AND 100"),
            new CheckConstraint("invoice_lines", "ck_invoice_lines_tax_components_sum",
                    "cgst_amount + sgst_amount + igst_amount = gst_amount"),
            new CheckConstraint("invoice_lines", "ck_invoice_lines_total_matches_taxable",
                    "line_total = taxable_amount + gst_amount"));

    @Override
    public Integer getChecksum() {
        return 2026121001;
    }

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        for (CheckConstraint check : CHECKS) {
            if (!constraintExists(connection, check.table(), check.name())) {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("ALTER TABLE " + check.table() + " ADD CONSTRAINT " + check.name()
                            + " CHECK (" + check.expression() + ")");
                }
            }
        }
    }

    private boolean constraintExists(Connection connection, String table, String constraint) throws Exception {
        String sql = "SELECT 1 FROM information_schema.table_constraints "
                + "WHERE LOWER(table_schema) = LOWER(CURRENT_SCHEMA()) "
                + "AND LOWER(table_name) = ? AND LOWER(constraint_name) = ? AND constraint_type = 'CHECK'";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, table);
            statement.setString(2, constraint);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }
}
