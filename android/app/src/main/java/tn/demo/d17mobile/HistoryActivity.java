
package tn.demo.d17mobile;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HistoryActivity extends AppCompatActivity {

    private static final String TAG = "HistoryActivity";

    // ================= COLORS =================

    private static final int COLOR_ACCENT =
            Color.parseColor("#1746A2");

    private static final int COLOR_DARK =
            Color.parseColor("#102B63");

    private static final int COLOR_GRAY =
            Color.parseColor("#8B96AA");

    private static final int COLOR_GREEN =
            Color.parseColor("#15965B");

    private static final int COLOR_RED =
            Color.rgb(220, 38, 38);

    private static final int COLOR_BORDER =
            Color.rgb(226, 232, 240);

    private static final int COLOR_BADGE_BG =
            Color.rgb(239, 246, 255);

    // ================= CUSTOMER =================

    private long customerId = -1L;
    private String accountNumber = "";
    private String filterMode = "ALL";

    // ================= XML VIEWS =================

    private TextView subtitleView;
    private TextView statusView;
    private TextView pullBannerView;

    private LinearLayout listContainer;
    private ScrollView historyScrollView;

    private Button btnAll;
    private Button btnSent;
    private Button btnReceived;

    // ================= VARIABLES =================

    private boolean isRefreshing = false;
    private float touchStartY = 0f;

    private final List<JSONObject> allCustomerTx =
            new ArrayList<>();

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    // ================= ON CREATE =================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_history);

        readIntentData();

        initViews();

        setupFilters();

        setupBottomNavigation();

        setupPullToRefresh();

        updateFilterButtonStyles();

        loadTransactionsHistory();
    }

    // ================= INTENT DATA =================

    private void readIntentData() {

        if (getIntent() == null) return;

        customerId = getIntent()
                .getLongExtra("customerId", -1L);

        String acc = getIntent()
                .getStringExtra("accountNumber");

        if (acc == null || acc.trim().isEmpty()) {

            acc = getIntent()
                    .getStringExtra("senderAccountNumber");
        }

        if (acc != null) {
            accountNumber = acc.trim();
        }
    }

    // ================= INIT XML =================

    private void initViews() {

        subtitleView = findViewById(R.id.subtitleView);
        statusView = findViewById(R.id.statusView);
        pullBannerView = findViewById(R.id.pullBannerView);

        listContainer = findViewById(R.id.listContainer);

        historyScrollView =
                findViewById(R.id.historyScrollView);

        btnAll = findViewById(R.id.btnAll);
        btnSent = findViewById(R.id.btnSent);
        btnReceived = findViewById(R.id.btnReceived);

        subtitleView.setText(
                !accountNumber.isEmpty()
                        ? "Compte : " + accountNumber
                        : "Client #" + customerId
        );

        pullBannerView.setVisibility(View.GONE);

        btnAll.setBackgroundTintList(null);
        btnSent.setBackgroundTintList(null);
        btnReceived.setBackgroundTintList(null);
    }

    // ================= FILTERS =================

    private void setupFilters() {

        btnAll.setOnClickListener(v ->
                setFilter("ALL"));

        btnSent.setOnClickListener(v ->
                setFilter("SENT"));

        btnReceived.setOnClickListener(v ->
                setFilter("RECEIVED"));
    }

    private void setFilter(String mode) {

        filterMode = mode;

        updateFilterButtonStyles();

        renderFilteredList();
    }

    private void updateFilterButtonStyles() {

        int inactiveBg =
                Color.parseColor("#2456B5");

        int inactiveText =
                Color.parseColor("#DCE7FF");

        styleChip(
                btnAll,
                "ALL".equals(filterMode),
                inactiveBg,
                inactiveText
        );

        styleChip(
                btnSent,
                "SENT".equals(filterMode),
                inactiveBg,
                inactiveText
        );

        styleChip(
                btnReceived,
                "RECEIVED".equals(filterMode),
                inactiveBg,
                inactiveText
        );
    }

    private void styleChip(
            Button btn,
            boolean active,
            int inactiveBg,
            int inactiveText
    ) {

        if (btn == null) return;

        GradientDrawable background =
                new GradientDrawable();

        background.setColor(
                active ? Color.WHITE : inactiveBg
        );

        background.setCornerRadius(dp(10));

        btn.setBackgroundTintList(null);

        btn.setBackground(background);

        btn.setTextColor(
                active ? COLOR_DARK : inactiveText
        );

        btn.setTypeface(
                null,
                active ? Typeface.BOLD : Typeface.NORMAL
        );
    }

    // ================= BOTTOM NAVIGATION =================

    private void setupBottomNavigation() {

        TextView homeTab =
                findViewById(R.id.homeTab);

        TextView cardsTab =
                findViewById(R.id.cardsTab);

        TextView transferTab =
                findViewById(R.id.transferTab);

        TextView historyTab =
                findViewById(R.id.historyTab);

        TextView profileTab =
                findViewById(R.id.profileTab);

        // HOME
        homeTab.setOnClickListener(v ->
                navigateTo(DashboardActivity.class));

        // CARDS
        cardsTab.setOnClickListener(v ->
                navigateTo(CardsActivity.class));

        // TRANSFER
        transferTab.setOnClickListener(v ->
                navigateTo(TransferActivity.class));

        // HISTORY
        historyTab.setOnClickListener(v ->
                loadTransactionsHistory());

        // PROFILE
        profileTab.setOnClickListener(v ->
                navigateTo(ProfileActivity.class));
    }

    // ================= NAVIGATE TO ACTIVITY =================

    private void navigateTo(Class<?> activityClass) {

        Intent intent = new Intent(
                HistoryActivity.this,
                activityClass
        );

        intent.putExtra(
                "customerId",
                customerId
        );

        intent.putExtra(
                "accountNumber",
                accountNumber
        );

        intent.putExtra(
                "senderAccountNumber",
                accountNumber
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP |
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        startActivity(intent);

        finish();
    }

    // ================= PULL TO REFRESH =================

    private void setupPullToRefresh() {

        historyScrollView.setOnTouchListener((v, event) -> {

            switch (event.getActionMasked()) {

                case MotionEvent.ACTION_DOWN:

                    touchStartY = event.getY();

                    break;

                case MotionEvent.ACTION_MOVE:

                    float pullDistance =
                            event.getY() - touchStartY;

                    if (historyScrollView.getScrollY() <= 0
                            && pullDistance > dp(115)
                            && !isRefreshing) {

                        touchStartY = event.getY();

                        loadTransactionsHistory();
                    }

                    break;

                case MotionEvent.ACTION_UP:

                    v.performClick();

                    break;

                default:
                    break;
            }

            return false;
        });
    }

    // ================= LOAD TRANSACTIONS =================

    private void loadTransactionsHistory() {

        if (isRefreshing || executor.isShutdown()) {
            return;
        }

        if (customerId <= 0 && accountNumber.isEmpty()) {

            statusView.setText("Compte non identifié.");

            return;
        }

        isRefreshing = true;

        pullBannerView.setVisibility(View.VISIBLE);

        statusView.setText(
                "Chargement depuis la base de données..."
        );

        executor.execute(() -> {

            List<JSONObject> results =
                    new ArrayList<>();

            HttpURLConnection conn = null;

            String errorMessage = null;

            try {

                String txUrl = ApiClient.TRANSACTION_URL;

                if (txUrl == null || txUrl.trim().isEmpty()) {

                    txUrl =
                            "http://localhost:8083/api/transactions";
                }

                URL url = new URL(txUrl);

                conn = (HttpURLConnection)
                        url.openConnection();

                conn.setRequestMethod("GET");

                conn.setRequestProperty(
                        "Accept",
                        "application/json"
                );

                conn.setConnectTimeout(8000);

                conn.setReadTimeout(8000);

                int responseCode =
                        conn.getResponseCode();

                if (responseCode == 200) {

                    StringBuilder response =
                            new StringBuilder();

                    try (BufferedReader reader =
                                 new BufferedReader(
                                         new InputStreamReader(
                                                 conn.getInputStream(),
                                                 StandardCharsets.UTF_8
                                         )
                                 )) {

                        String line;

                        while ((line = reader.readLine()) != null) {

                            response.append(line);
                        }
                    }

                    JSONArray transactions =
                            extractTransactionsArray(
                                    response.toString()
                            );

                    String customerIdString =
                            String.valueOf(customerId);

                    String normalizedAccount =
                            accountNumber.trim();

                    for (int i = 0;
                         i < transactions.length();
                         i++) {

                        JSONObject item =
                                transactions.optJSONObject(i);

                        if (item == null) continue;

                        String fromAcc =
                                getSenderAccount(item);

                        String toAcc =
                                getRecipientAccount(item);

                        String txCustomerId = optAny(
                                item,
                                "customerId",
                                "customer_id"
                        );

                        String senderCustomerId = optAny(
                                item,
                                "senderCustomerId",
                                "sender_customer_id"
                        );

                        String receiverCustomerId = optAny(
                                item,
                                "receiverCustomerId",
                                "receiver_customer_id"
                        );

                        boolean matchAccount =
                                !normalizedAccount.isEmpty()
                                        && (
                                        normalizedAccount
                                                .equalsIgnoreCase(fromAcc)
                                                ||
                                                normalizedAccount
                                                        .equalsIgnoreCase(toAcc)
                                );

                        boolean matchCustomer =
                                customerId > 0
                                        && (
                                        customerIdString.equals(txCustomerId)
                                                ||
                                                customerIdString.equals(senderCustomerId)
                                                ||
                                                customerIdString.equals(receiverCustomerId)
                                );

                        if (matchAccount || matchCustomer) {

                            results.add(item);
                        }
                    }

                    Collections.reverse(results);

                } else {

                    errorMessage =
                            "Erreur serveur : " + responseCode;
                }

            } catch (Exception e) {

                Log.e(
                        TAG,
                        "Erreur chargement historique",
                        e
                );

                errorMessage =
                        "Impossible de charger les transactions.";

            } finally {

                if (conn != null) {

                    conn.disconnect();
                }
            }

            final String finalError = errorMessage;

            runOnUiThread(() -> {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                isRefreshing = false;

                pullBannerView.setVisibility(View.GONE);

                if (finalError != null) {

                    statusView.setText(finalError);

                    showMessage(finalError);

                    return;
                }

                allCustomerTx.clear();

                allCustomerTx.addAll(results);

                renderFilteredList();
            });
        });
    }

    // ================= JSON PARSING =================

    private JSONArray extractTransactionsArray(String raw)
            throws org.json.JSONException {

        if (raw == null || raw.trim().isEmpty()) {

            return new JSONArray();
        }

        String trimmed = raw.trim();

        if (trimmed.startsWith("[")) {

            return new JSONArray(trimmed);
        }

        if (trimmed.startsWith("{")) {

            JSONObject object =
                    new JSONObject(trimmed);

            String[] keys = {
                    "transactions",
                    "data",
                    "content",
                    "items"
            };

            for (String key : keys) {

                JSONArray array =
                        object.optJSONArray(key);

                if (array != null) {

                    return array;
                }
            }
        }

        throw new org.json.JSONException(
                "Format de transactions non reconnu"
        );
    }

    // ================= ACCOUNT HELPERS =================

    private String getSenderAccount(JSONObject tx) {

        return optAny(
                tx,
                "account_number",
                "accountNumber",
                "senderAccountNumber",
                "senderAccount",
                "sourceAccount",
                "fromAccount"
        );
    }

    private String getRecipientAccount(JSONObject tx) {

        return optAny(
                tx,
                "recipient_account_number",
                "recipientAccountNumber",
                "receiverAccountNumber",
                "receiverAccount",
                "destinationAccount",
                "toAccount"
        );
    }

    // ================= TRANSACTION TYPE =================

    private boolean isAdminDepositTx(
            JSONObject tx,
            String fromAcc,
            String toAcc
    ) {

        String type = optAny(
                tx,
                "type",
                "operationType",
                "operation"
        ).trim().toUpperCase(Locale.ROOT);

        return "DEPOT".equals(type)
                || "DEPOSIT".equals(type)
                || "ADMIN".equalsIgnoreCase(fromAcc);
    }

    private boolean isOutgoingTx(
            JSONObject tx,
            String fromAcc,
            String toAcc,
            String normalizedAccount
    ) {

        if (isAdminDepositTx(tx, fromAcc, toAcc)) {

            return false;
        }

        if (!normalizedAccount.isEmpty()) {

            if (normalizedAccount.equalsIgnoreCase(fromAcc)) {

                return true;
            }

            if (normalizedAccount.equalsIgnoreCase(toAcc)) {

                return false;
            }
        }

        String type = optAny(
                tx,
                "type",
                "operationType",
                "operation"
        ).toUpperCase(Locale.ROOT);

        if ("RETRAIT".equals(type)
                || "WITHDRAWAL".equals(type)) {

            return true;
        }

        String senderId = optAny(
                tx,
                "senderCustomerId",
                "sender_customer_id"
        );

        return customerId > 0
                && String.valueOf(customerId).equals(senderId);
    }

    // ================= RENDER TRANSACTIONS =================

    private void renderFilteredList() {

        listContainer.removeAllViews();

        List<JSONObject> filtered =
                new ArrayList<>();

        String normalizedAccount =
                accountNumber.trim();

        for (JSONObject tx : allCustomerTx) {

            String fromAcc =
                    getSenderAccount(tx);

            String toAcc =
                    getRecipientAccount(tx);

            boolean outgoing = isOutgoingTx(
                    tx,
                    fromAcc,
                    toAcc,
                    normalizedAccount
            );

            if ("SENT".equals(filterMode)
                    && !outgoing) {

                continue;
            }

            if ("RECEIVED".equals(filterMode)
                    && outgoing) {

                continue;
            }

            filtered.add(tx);
        }

        statusView.setText(
                "Total : "
                        + filtered.size()
                        + " transaction(s)"
        );

        if (filtered.isEmpty()) {

            showEmptyState();

            return;
        }

        for (JSONObject tx : filtered) {

            View card = createTransactionCard(
                    tx,
                    normalizedAccount
            );

            listContainer.addView(card);
        }
    }

    // ================= EMPTY STATE =================

    private void showEmptyState() {

        TextView emptyView = new TextView(this);

        emptyView.setText(
                "Aucune transaction trouvée."
        );

        emptyView.setTextSize(14);

        emptyView.setTextColor(COLOR_GRAY);

        emptyView.setGravity(Gravity.CENTER);

        emptyView.setPadding(
                dp(4),
                dp(30),
                dp(4),
                dp(16)
        );

        listContainer.addView(emptyView);
    }

    // ================= TRANSACTION CARD =================

    private View createTransactionCard(
            JSONObject tx,
            String normalizedAccount
    ) {

        String reference = optAny(
                tx,
                "transaction_reference",
                "transactionReference",
                "reference"
        );

        String type = optAny(
                tx,
                "type",
                "operationType",
                "operation"
        );

        String fromAcc =
                getSenderAccount(tx);

        String toAcc =
                getRecipientAccount(tx);

        String currency = optAny(
                tx,
                "currency"
        );

        if (currency.isEmpty()) {

            currency = "TND";
        }

        String date = optAny(
                tx,
                "created_at",
                "createdAt",
                "timestamp",
                "date"
        );

        BigDecimal amount = BigDecimal.ZERO;

        String rawAmount = optAny(tx, "amount")
                .replace(" ", "")
                .replace(",", ".");

        if (!rawAmount.isEmpty()) {

            try {

                amount = new BigDecimal(rawAmount);

            } catch (Exception e) {

                Log.e(TAG, "Montant invalide", e);
            }
        }

        boolean adminDeposit = isAdminDepositTx(
                tx,
                fromAcc,
                toAcc
        );

        boolean outgoing = isOutgoingTx(
                tx,
                fromAcc,
                toAcc,
                normalizedAccount
        );

        String sign = outgoing ? "- " : "+ ";

        int amountColor =
                outgoing ? COLOR_RED : COLOR_GREEN;

        String defaultLabel = adminDeposit
                ? "Dépôt admin"
                : outgoing
                  ? "Transfert envoyé"
                  : "Transfert reçu";

        // ================= CARD CONTAINER =================

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(
                LinearLayout.HORIZONTAL
        );

        card.setGravity(Gravity.CENTER_VERTICAL);

        card.setPadding(
                dp(16),
                dp(14),
                dp(16),
                dp(14)
        );

        GradientDrawable cardBackground =
                new GradientDrawable();

        cardBackground.setColor(Color.WHITE);

        cardBackground.setCornerRadius(dp(14));

        cardBackground.setStroke(
                dp(1),
                COLOR_BORDER
        );

        card.setBackground(cardBackground);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(10);

        card.setLayoutParams(cardParams);

        // ================= TRANSACTION ICON =================

        TextView iconView = new TextView(this);

        iconView.setText(
                adminDeposit ? "+" : outgoing ? "↗" : "↙"
        );

        iconView.setTextSize(18);

        iconView.setTextColor(
                adminDeposit || !outgoing
                        ? COLOR_GREEN
                        : COLOR_ACCENT
        );

        iconView.setTypeface(
                null,
                Typeface.BOLD
        );

        iconView.setGravity(Gravity.CENTER);

        GradientDrawable iconBackground =
                new GradientDrawable();

        iconBackground.setColor(COLOR_BADGE_BG);

        iconBackground.setCornerRadius(dp(22));

        iconView.setBackground(iconBackground);

        iconView.setLayoutParams(
                new LinearLayout.LayoutParams(
                        dp(44),
                        dp(44)
                )
        );

        // ================= TEXT COLUMN =================

        LinearLayout textColumn =
                new LinearLayout(this);

        textColumn.setOrientation(
                LinearLayout.VERTICAL
        );

        LinearLayout.LayoutParams textParams =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                );

        textParams.leftMargin = dp(12);

        textParams.rightMargin = dp(8);

        textColumn.setLayoutParams(textParams);

        // ================= TRANSACTION TITLE =================

        TextView typeView = new TextView(this);

        typeView.setText(
                type.isEmpty() ? defaultLabel : type
        );

        typeView.setTextSize(15);

        typeView.setTypeface(
                null,
                Typeface.BOLD
        );

        typeView.setTextColor(COLOR_DARK);

        typeView.setMaxLines(1);

        // ================= TRANSACTION DETAILS =================

        StringBuilder details =
                new StringBuilder();

        if (!reference.isEmpty()) {

            details.append("Réf: ")
                    .append(reference)
                    .append(" • ");
        }

        if (adminDeposit) {

            details.append("Admin");

        } else {

            details.append(
                    outgoing
                            ? "Vers " + toAcc
                            : "De " + fromAcc
            );
        }

        if (!date.isEmpty()) {

            details.append(" • ")
                    .append(date);
        }

        TextView detailsView = new TextView(this);

        detailsView.setText(details.toString());

        detailsView.setTextSize(12);

        detailsView.setTextColor(COLOR_GRAY);

        detailsView.setPadding(
                0,
                dp(3),
                0,
                0
        );

        detailsView.setMaxLines(2);

        textColumn.addView(typeView);

        textColumn.addView(detailsView);

        // ================= TRANSACTION AMOUNT =================

        TextView amountView = new TextView(this);

        amountView.setText(
                sign
                        + formatAmount(amount.abs())
                        + " "
                        + currency
        );

        amountView.setTextSize(14);

        amountView.setTypeface(
                null,
                Typeface.BOLD
        );

        amountView.setTextColor(amountColor);

        // ================= ADD COMPONENTS =================

        card.addView(iconView);

        card.addView(textColumn);

        card.addView(amountView);

        return card;
    }

    // ================= JSON HELPER =================

    private String optAny(
            JSONObject object,
            String... keys
    ) {

        if (object == null || keys == null) {

            return "";
        }

        for (String key : keys) {

            if (object.has(key)
                    && !object.isNull(key)) {

                String value = object
                        .optString(key, "")
                        .trim();

                if (!value.isEmpty()
                        && !"null".equalsIgnoreCase(value)) {

                    return value;
                }
            }
        }

        return "";
    }

    // ================= FORMAT AMOUNT =================

    private String formatAmount(BigDecimal amount) {

        DecimalFormatSymbols symbols =
                new DecimalFormatSymbols(Locale.FRANCE);

        symbols.setGroupingSeparator(' ');

        symbols.setDecimalSeparator(',');

        DecimalFormat formatter =
                new DecimalFormat(
                        "#,##0.000",
                        symbols
                );

        return formatter.format(amount);
    }

    // ================= TOAST =================

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    // ================= DP CONVERSION =================

    private int dp(int value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    // ================= ON DESTROY =================

    @Override
    protected void onDestroy() {

        super.onDestroy();

        executor.shutdownNow();
    }
}
