
package tn.demo.d17mobile;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TransferActivity extends AppCompatActivity {

    private static final String TAG = "TransferActivity";

    private static final String TRANSFER_URL =
            "http://localhost:8083/api/transactions/transfer";

    private static final String CUSTOMER_ACCOUNTS_URL =
            "http://localhost:8082/api/accounts/customer/";

    private EditText phoneInput;
    private EditText amountInput;

    private Button continueButton;

    private ScrollView transferScrollView;

    private TextView refreshBannerView;

    // ================= NAVBAR =================

    private TextView homeTab;
    private TextView cardsTab;
    private TextView transferTab;
    private TextView historyTab;
    private TextView profileTab;

    // ================= CUSTOMER DATA =================

    private String senderAccountNumber = "";

    private long customerId = -1L;

    private boolean isRefreshing = false;
    private boolean isSubmitting = false;

    private float touchStartY = 0f;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    // ================= ON CREATE =================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_transfer);

        phoneInput = findViewById(R.id.phoneInput);

        amountInput = findViewById(R.id.amountInput);

        continueButton = findViewById(R.id.continueButton);

        transferScrollView =
                findViewById(R.id.transferScrollView);

        readIntentData();

        TextView backButton =
                findViewById(R.id.backButton);

        if (backButton != null) {

            backButton.setOnClickListener(v ->
                    navigateTo(DashboardActivity.class));
        }

        continueButton.setOnClickListener(v ->
                validateTransferDetails());

        setupPullToRefreshBanner();

        setupPullToRefresh();

        setupBottomNavbar();
    }

    // ================= INTENT DATA =================

    private void readIntentData() {

        Intent intent = getIntent();

        if (intent == null) return;

        customerId = intent.getLongExtra(
                "customerId",
                -1L
        );

        senderAccountNumber = intent.getStringExtra(
                "senderAccountNumber"
        );

        if (senderAccountNumber == null
                || senderAccountNumber.trim().isEmpty()) {

            senderAccountNumber = intent.getStringExtra(
                    "accountNumber"
            );
        }

        if (senderAccountNumber == null) {

            senderAccountNumber = "";
        }

        senderAccountNumber = senderAccountNumber.trim();
    }

    // ================= BOTTOM NAVBAR =================

    private void setupBottomNavbar() {

        homeTab = findViewById(R.id.homeTab);

        cardsTab = findViewById(R.id.cardsTab);

        transferTab = findViewById(R.id.transferTab);

        historyTab = findViewById(R.id.historyTab);

        profileTab = findViewById(R.id.profileTab);

        // HOME

        if (homeTab != null) {

            homeTab.setOnClickListener(v ->
                    navigateTo(DashboardActivity.class));
        }

        // CARDS

        if (cardsTab != null) {

            cardsTab.setOnClickListener(v ->
                    navigateTo(CardsActivity.class));
        }

        // TRANSFER

        if (transferTab != null) {

            transferTab.setOnClickListener(v ->
                    refreshTransferScreen());
        }

        // HISTORY

        if (historyTab != null) {

            historyTab.setOnClickListener(v ->
                    navigateTo(HistoryActivity.class));
        }

        // PROFILE

        if (profileTab != null) {

            profileTab.setOnClickListener(v ->
                    navigateTo(ProfileActivity.class));
        }
    }

    // ================= NAVIGATION =================

    private void navigateTo(Class<?> destination) {

        if (isSubmitting) {

            showMessage("Transfert en cours...");

            return;
        }

        Intent intent = new Intent(
                TransferActivity.this,
                destination
        );

        intent.putExtra(
                "customerId",
                customerId
        );

        intent.putExtra(
                "accountNumber",
                senderAccountNumber
        );

        intent.putExtra(
                "senderAccountNumber",
                senderAccountNumber
        );

        String[] keys = {
                "customerName",
                "firstName",
                "lastName",
                "email",
                "phone",
                "currency"
        };

        for (String key : keys) {

            String value =
                    getIntent().getStringExtra(key);

            if (value != null) {

                intent.putExtra(key, value);
            }
        }

        startActivity(intent);

        finish();
    }

    // ================= REFRESH BANNER =================

    private void setupPullToRefreshBanner() {

        if (transferScrollView == null) return;

        View child = transferScrollView.getChildAt(0);

        if (child instanceof LinearLayout) {

            LinearLayout contentRoot =
                    (LinearLayout) child;

            refreshBannerView = new TextView(this);

            refreshBannerView.setText(
                    "Actualisation en cours..."
            );

            refreshBannerView.setGravity(
                    Gravity.CENTER
            );

            refreshBannerView.setTextSize(12);

            refreshBannerView.setTypeface(
                    null,
                    Typeface.BOLD
            );

            refreshBannerView.setTextColor(
                    Color.parseColor("#1746A2")
            );

            refreshBannerView.setBackgroundColor(
                    Color.parseColor("#E1EAFE")
            );

            refreshBannerView.setPadding(
                    dp(12),
                    dp(8),
                    dp(12),
                    dp(8)
            );

            refreshBannerView.setVisibility(View.GONE);

            contentRoot.addView(refreshBannerView, 0);
        }
    }

    // ================= PULL TO REFRESH =================

    private void setupPullToRefresh() {

        if (transferScrollView == null) return;

        transferScrollView.setOnTouchListener(
                (v, event) -> {

                    switch (event.getActionMasked()) {

                        case MotionEvent.ACTION_DOWN:

                            touchStartY = event.getY();

                            break;

                        case MotionEvent.ACTION_MOVE:

                            float distance =
                                    event.getY() - touchStartY;

                            if (transferScrollView.getScrollY() <= 0
                                    && distance > dp(115)
                                    && !isRefreshing
                                    && !isSubmitting) {

                                touchStartY = event.getY();

                                refreshTransferScreen();
                            }

                            break;

                        case MotionEvent.ACTION_UP:

                            v.performClick();

                            break;

                        default:

                            break;
                    }

                    return false;
                }
        );
    }

    // ================= REFRESH SCREEN =================

    private void refreshTransferScreen() {

        if (isRefreshing
                || isSubmitting
                || executor.isShutdown()) {

            return;
        }

        if (customerId <= 0) {

            showMessage("Client non identifié");

            return;
        }

        isRefreshing = true;

        continueButton.setEnabled(false);

        if (refreshBannerView != null) {

            refreshBannerView.setVisibility(View.VISIBLE);
        }

        phoneInput.setError(null);

        amountInput.setError(null);

        executor.execute(() -> {

            String latestAccount =
                    fetchActiveAccountNumber(customerId);

            runOnUiThread(() -> {

                if (isFinishing() || isDestroyed()) return;

                isRefreshing = false;

                continueButton.setEnabled(true);

                if (refreshBannerView != null) {

                    refreshBannerView.setVisibility(
                            View.GONE
                    );
                }

                if (latestAccount != null
                        && !latestAccount.trim().isEmpty()) {

                    senderAccountNumber =
                            latestAccount.trim();

                    showMessage("Données actualisées");

                } else {

                    showMessage(
                            "Impossible d'actualiser le compte"
                    );
                }
            });
        });
    }

    // ================= VALIDATE TRANSFER =================

    private void validateTransferDetails() {

        if (isSubmitting || isRefreshing) return;

        if (customerId <= 0) {

            showMessage("Client non identifié");

            return;
        }

        String phone = phoneInput.getText()
                .toString()
                .trim()
                .replace(" ", "")
                .replace("-", "");

        if (phone.startsWith("+216")) {

            phone = phone.substring(4);
        }

        String amountText = amountInput.getText()
                .toString()
                .trim()
                .replace(",", ".");

        // Validate phone number

        if (!phone.matches("[2459][0-9]{7}")) {

            phoneInput.setError(
                    "Numéro de téléphone invalide"
            );

            phoneInput.requestFocus();

            return;
        }

        // Validate amount

        BigDecimal amount;

        try {

            if (!amountText.matches("[0-9]+(\\.[0-9]+)?")) {

                throw new NumberFormatException();
            }

            amount = new BigDecimal(amountText);

        } catch (Exception e) {

            amountInput.setError("Montant invalide");

            amountInput.requestFocus();

            return;
        }

        if (amount.compareTo(BigDecimal.ZERO) <= 0) {

            amountInput.setError(
                    "Le montant doit être supérieur à zéro"
            );

            amountInput.requestFocus();

            return;
        }

        if (amount.scale() > 3) {

            amountInput.setError(
                    "Maximum 3 chiffres après la virgule"
            );

            amountInput.requestFocus();

            return;
        }

        showPinDialog(phone, amount);
    }

    // ================= PIN DIALOG =================

    private void showPinDialog(
            String phone,
            BigDecimal amount
    ) {

        int blue = Color.parseColor("#2363EB");

        int dark = Color.parseColor("#192337");

        int gray = Color.parseColor("#6E788C");

        LinearLayout container =
                new LinearLayout(this);

        container.setOrientation(
                LinearLayout.VERTICAL
        );

        container.setGravity(
                Gravity.CENTER_HORIZONTAL
        );

        container.setPadding(
                dp(24),
                dp(20),
                dp(24),
                dp(24)
        );

        // Lock icon

        TextView lockIcon = new TextView(this);

        lockIcon.setText("🔒");

        lockIcon.setTextSize(32);

        lockIcon.setGravity(Gravity.CENTER);

        lockIcon.setBackground(
                createRoundedBackground(
                        Color.parseColor("#EFF6FF"),
                        Color.TRANSPARENT,
                        24
                )
        );

        container.addView(
                lockIcon,
                new LinearLayout.LayoutParams(
                        dp(72),
                        dp(72)
                )
        );

        // Title

        TextView title = new TextView(this);

        title.setText("Security Verification");

        title.setTextSize(20);

        title.setTypeface(null, Typeface.BOLD);

        title.setTextColor(dark);

        title.setGravity(Gravity.CENTER);

        title.setPadding(0, dp(20), 0, dp(10));

        container.addView(title);

        // Description

        TextView description = new TextView(this);

        description.setText(
                "Enter your 4-digit PIN to confirm this transfer."
        );

        description.setTextSize(14);

        description.setTextColor(gray);

        description.setGravity(Gravity.CENTER);

        container.addView(description);

        // PIN input

        EditText pinInput = new EditText(this);

        pinInput.setHint("••••");

        pinInput.setTextSize(26);

        pinInput.setTextColor(dark);

        pinInput.setTypeface(null, Typeface.BOLD);

        pinInput.setGravity(Gravity.CENTER);

        pinInput.setInputType(
                InputType.TYPE_CLASS_NUMBER
                        | InputType.TYPE_NUMBER_VARIATION_PASSWORD
        );

        pinInput.setSingleLine(true);

        pinInput.setFilters(
                new InputFilter[]{
                        new InputFilter.LengthFilter(4)
                }
        );

        pinInput.setBackground(
                createRoundedBackground(
                        Color.parseColor("#F8FAFC"),
                        Color.parseColor("#DCE6F5"),
                        16
                )
        );

        LinearLayout.LayoutParams pinParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(64)
                );

        pinParams.topMargin = dp(24);

        container.addView(pinInput, pinParams);

        // Transfer information

        TextView transferInfo = new TextView(this);

        transferInfo.setText(
                "Montant : " + amount.toPlainString()
                        + " TND"
                        + "\nDestinataire : " + phone
        );

        transferInfo.setTextSize(13);

        transferInfo.setTextColor(gray);

        transferInfo.setGravity(Gravity.CENTER);

        transferInfo.setPadding(
                0,
                dp(16),
                0,
                0
        );

        container.addView(transferInfo);

        AlertDialog dialog =
                new AlertDialog.Builder(this)

                        .setView(container)

                        .setNegativeButton(
                                "Cancel",
                                null
                        )

                        .setPositiveButton(
                                "Confirm",
                                null
                        )

                        .create();

        dialog.setOnShowListener(d -> {

            Button confirmButton =
                    dialog.getButton(
                            AlertDialog.BUTTON_POSITIVE
                    );

            confirmButton.setTextColor(blue);

            confirmButton.setTypeface(
                    null,
                    Typeface.BOLD
            );

            confirmButton.setOnClickListener(v -> {

                String pin = pinInput.getText()
                        .toString()
                        .trim();

                // PIN must contain exactly 4 digits

                if (!pin.matches("[0-9]{4}")) {

                    pinInput.setError(
                            "Enter exactly 4 digits"
                    );

                    pinInput.requestFocus();

                    return;
                }

                hideKeyboard(pinInput);

                pinInput.setText("");

                dialog.dismiss();

                submitTransfer(
                        phone,
                        amount,
                        pin
                );
            });
        });

        dialog.show();

        pinInput.requestFocus();

        pinInput.postDelayed(() -> {

            if (dialog.isShowing()) {

                showKeyboard(pinInput);
            }

        }, 200);
    }

    // ================= SUBMIT TRANSFER =================

    private void submitTransfer(
            String phone,
            BigDecimal amount,
            String pin
    ) {

        if (isSubmitting || executor.isShutdown()) {

            return;
        }

        isSubmitting = true;

        continueButton.setEnabled(false);

        continueButton.setText(
                "Transfert en cours..."
        );

        final String requestedAccount =
                senderAccountNumber;

        executor.execute(() -> {

            HttpURLConnection connection = null;

            try {

                String resolvedAccount =
                        requestedAccount;

                if (resolvedAccount == null
                        || resolvedAccount.trim().isEmpty()) {

                    resolvedAccount =
                            fetchActiveAccountNumber(customerId);
                }

                if (resolvedAccount == null
                        || resolvedAccount.trim().isEmpty()) {

                    showTransferError(
                            "Aucun compte actif trouvé."
                    );

                    return;
                }

                final String finalSenderAccount =
                        resolvedAccount.trim();

                URL url = new URL(TRANSFER_URL);

                connection = (HttpURLConnection)
                        url.openConnection();

                connection.setRequestMethod("POST");

                connection.setRequestProperty(
                        "Content-Type",
                        "application/json"
                );

                connection.setRequestProperty(
                        "Accept",
                        "application/json"
                );

                connection.setConnectTimeout(10000);

                connection.setReadTimeout(10000);

                connection.setDoOutput(true);

                // JSON request

                JSONObject request = new JSONObject();

                request.put(
                        "senderAccountNumber",
                        finalSenderAccount
                );

                request.put(
                        "recipientPhone",
                        phone
                );

                request.put(
                        "amount",
                        amount
                );

                request.put(
                        "pin",
                        pin
                );

                // Send request

                try (OutputStream output =
                             connection.getOutputStream()) {

                    output.write(
                            request.toString().getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );
                }

                int responseCode =
                        connection.getResponseCode();

                InputStream input =
                        responseCode >= 200
                                && responseCode < 300

                                ? connection.getInputStream()

                                : connection.getErrorStream();

                String responseBody =
                        readResponse(input);

                // SUCCESS

                if (responseCode == 200
                        || responseCode == 201) {

                    JSONObject transaction = null;

                    try {

                        if (!responseBody.trim().isEmpty()) {

                            transaction =
                                    new JSONObject(responseBody);
                        }

                    } catch (Exception ignored) {
                    }

                    final JSONObject finalTransaction =
                            transaction;

                    runOnUiThread(() -> {

                        if (isFinishing()
                                || isDestroyed()) return;

                        senderAccountNumber =
                                finalSenderAccount;

                        resetButton();

                        String status = optStringAny(
                                finalTransaction,
                                "status"
                        );

                        if ("FAILED".equalsIgnoreCase(status)
                                || "REJECTED".equalsIgnoreCase(status)
                                || "CANCELLED".equalsIgnoreCase(status)) {

                            showMessage(
                                    "Transfert non effectué : " + status
                            );

                            return;
                        }

                        onTransferSuccess(
                                finalTransaction,
                                finalSenderAccount,
                                phone,
                                amount
                        );
                    });

                } else {

                    String error =
                            "Échec du transfert ("
                                    + responseCode + ")";

                    try {

                        JSONObject errorJson =
                                new JSONObject(responseBody);

                        error = errorJson.optString(
                                "message",
                                error
                        );

                    } catch (Exception ignored) {
                    }

                    showTransferError(error);
                }

            } catch (Exception e) {

                Log.e(
                        TAG,
                        "Erreur de communication",
                        e
                );

                showTransferError(
                        "Résultat du transfert inconnu. "
                                + "Vérifiez l'historique avant de réessayer."
                );

            } finally {

                if (connection != null) {

                    connection.disconnect();
                }
            }
        });
    }

    // ================= READ RESPONSE =================

    private String readResponse(InputStream input)
            throws Exception {

        if (input == null) return "";

        StringBuilder response =
                new StringBuilder();

        try (BufferedReader reader =
                     new BufferedReader(
                             new InputStreamReader(
                                     input,
                                     StandardCharsets.UTF_8
                             )
                     )) {

            String line;

            while ((line = reader.readLine()) != null) {

                response.append(line);
            }
        }

        return response.toString();
    }

    // ================= TRANSFER ERROR =================

    private void showTransferError(String message) {

        runOnUiThread(() -> {

            if (isFinishing() || isDestroyed()) return;

            resetButton();

            Toast.makeText(
                    TransferActivity.this,
                    message,
                    Toast.LENGTH_LONG
            ).show();
        });
    }

    // ================= FETCH ACTIVE ACCOUNT =================

    private String fetchActiveAccountNumber(long custId) {

        if (custId <= 0) return null;

        HttpURLConnection connection = null;

        try {

            URL url = new URL(
                    CUSTOMER_ACCOUNTS_URL + custId
            );

            connection = (HttpURLConnection)
                    url.openConnection();

            connection.setRequestMethod("GET");

            connection.setRequestProperty(
                    "Accept",
                    "application/json"
            );

            connection.setConnectTimeout(8000);

            connection.setReadTimeout(8000);

            if (connection.getResponseCode() == 200) {

                String response = readResponse(
                        connection.getInputStream()
                );

                JSONArray accounts =
                        new JSONArray(response);

                for (int i = 0; i < accounts.length(); i++) {

                    JSONObject account =
                            accounts.optJSONObject(i);

                    if (account == null) continue;

                    String status = account.optString(
                            "status",
                            ""
                    );

                    String number = account.optString(
                            "accountNumber",
                            ""
                    );

                    if ("ACTIVE".equalsIgnoreCase(status)
                            && !number.trim().isEmpty()) {

                        return number.trim();
                    }
                }
            }

        } catch (Exception e) {

            Log.e(
                    TAG,
                    "Erreur récupération du compte",
                    e
            );

        } finally {

            if (connection != null) {

                connection.disconnect();
            }
        }

        return null;
    }

    // ================= RESET BUTTON =================

    private void resetButton() {

        isSubmitting = false;

        continueButton.setEnabled(true);

        continueButton.setText("Continue →");
    }

    // ================= TRANSFER SUCCESS =================

    private void onTransferSuccess(
            JSONObject transaction,
            String senderAccount,
            String recipientPhone,
            BigDecimal amount
    ) {

        String status = optStringAny(
                transaction,
                "status"
        );

        if ("COMPLETED".equalsIgnoreCase(status)) {

            showMessage(
                    "Transfer completed successfully!"
            );

        } else {

            showMessage(
                    "Réponse du serveur reçue"
            );
        }

        phoneInput.setText("");

        amountInput.setText("");

        showReceiptDialog(
                transaction,
                senderAccount,
                recipientPhone,
                amount
        );
    }

    // ================= RECEIPT DIALOG =================

    private void showReceiptDialog(
            JSONObject transaction,
            String senderAccount,
            String recipientPhone,
            BigDecimal amount
    ) {

        int green = Color.parseColor("#16A34A");

        int dark = Color.parseColor("#192337");

        int gray = Color.parseColor("#64748B");

        int blue = Color.parseColor("#2363EB");

        String reference = firstNonEmpty(
                optStringAny(
                        transaction,
                        "transactionReference",
                        "reference",
                        "id"
                ),
                "—"
        );

        String status = firstNonEmpty(
                optStringAny(transaction, "status"),
                "À vérifier"
        );

        boolean completed =
                "COMPLETED".equalsIgnoreCase(status);

        String currency = firstNonEmpty(
                optStringAny(transaction, "currency"),
                "TND"
        );

        String amountValue = firstNonEmpty(
                optStringAny(transaction, "amount"),
                amount.toPlainString()
        );

        String createdAt = firstNonEmpty(
                optStringAny(
                        transaction,
                        "createdAt",
                        "timestamp",
                        "date"
                ),
                "—"
        );

        LinearLayout root = new LinearLayout(this);

        root.setOrientation(
                LinearLayout.VERTICAL
        );

        root.setGravity(
                Gravity.CENTER_HORIZONTAL
        );

        root.setPadding(
                dp(20),
                dp(24),
                dp(20),
                dp(16)
        );

        // Status icon

        TextView checkIcon = new TextView(this);

        checkIcon.setText(completed ? "✓" : "…");

        checkIcon.setTextSize(32);

        checkIcon.setTextColor(completed ? green : blue);

        checkIcon.setGravity(Gravity.CENTER);

        checkIcon.setTypeface(null, Typeface.BOLD);

        checkIcon.setBackground(
                createRoundedBackground(
                        Color.parseColor(
                                completed ? "#DCFCE7" : "#EFF6FF"
                        ),
                        Color.TRANSPARENT,
                        24
                )
        );

        root.addView(
                checkIcon,
                new LinearLayout.LayoutParams(
                        dp(64),
                        dp(64)
                )
        );

        // Receipt title

        TextView title = new TextView(this);

        title.setText("Reçu de Transaction");

        title.setTextSize(20);

        title.setTypeface(null, Typeface.BOLD);

        title.setTextColor(dark);

        title.setGravity(Gravity.CENTER);

        title.setPadding(
                0,
                dp(16),
                0,
                dp(8)
        );

        root.addView(title);

        // Amount

        TextView amountView = new TextView(this);

        amountView.setText(
                amountValue + " " + currency
        );

        amountView.setTextSize(26);

        amountView.setTextColor(
                completed ? green : dark
        );

        amountView.setTypeface(null, Typeface.BOLD);

        amountView.setGravity(Gravity.CENTER);

        root.addView(amountView);

        // Details card

        LinearLayout detailsCard =
                new LinearLayout(this);

        detailsCard.setOrientation(
                LinearLayout.VERTICAL
        );

        detailsCard.setPadding(
                dp(14),
                dp(12),
                dp(14),
                dp(12)
        );

        detailsCard.setBackground(
                createRoundedBackground(
                        Color.parseColor("#F8FAFC"),
                        Color.parseColor("#E2E8F0"),
                        12
                )
        );

        LinearLayout.LayoutParams detailsParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        detailsParams.topMargin = dp(20);

        addReceiptRow(
                detailsCard,
                "Référence",
                reference,
                dark,
                gray,
                true
        );

        addReceiptRow(
                detailsCard,
                "Statut",
                status,
                completed ? green : blue,
                gray,
                true
        );

        addReceiptRow(
                detailsCard,
                "De (Compte)",
                senderAccount,
                dark,
                gray,
                false
        );

        addReceiptRow(
                detailsCard,
                "Vers (Téléphone)",
                recipientPhone,
                dark,
                gray,
                false
        );

        addReceiptRow(
                detailsCard,
                "Date",
                createdAt,
                dark,
                gray,
                false
        );

        root.addView(
                detailsCard,
                detailsParams
        );

        AlertDialog receiptDialog =
                new AlertDialog.Builder(this)

                        .setView(root)

                        .setCancelable(false)

                        .setPositiveButton(
                                "Terminer",
                                (dialog, which) -> {

                                    if (completed) {

                                        setResult(RESULT_OK);
                                    }

                                    navigateTo(
                                            DashboardActivity.class
                                    );
                                }
                        )

                        .create();

        receiptDialog.setOnShowListener(d -> {

            Button button =
                    receiptDialog.getButton(
                            AlertDialog.BUTTON_POSITIVE
                    );

            button.setTextColor(blue);

            button.setTypeface(
                    null,
                    Typeface.BOLD
            );
        });

        receiptDialog.show();
    }

    // ================= RECEIPT ROW =================

    private void addReceiptRow(
            LinearLayout parent,
            String label,
            String value,
            int valueColor,
            int labelColor,
            boolean boldValue
    ) {

        LinearLayout row = new LinearLayout(this);

        row.setOrientation(
                LinearLayout.HORIZONTAL
        );

        row.setPadding(
                0,
                dp(6),
                0,
                dp(6)
        );

        TextView labelView = new TextView(this);

        labelView.setText(label);

        labelView.setTextSize(13);

        labelView.setTextColor(labelColor);

        labelView.setLayoutParams(
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        0.42f
                )
        );

        TextView valueView = new TextView(this);

        valueView.setText(value);

        valueView.setTextSize(13);

        valueView.setTextColor(valueColor);

        valueView.setGravity(Gravity.END);

        if (boldValue) {

            valueView.setTypeface(
                    null,
                    Typeface.BOLD
            );
        }

        valueView.setLayoutParams(
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        0.58f
                )
        );

        row.addView(labelView);

        row.addView(valueView);

        parent.addView(row);
    }

    // ================= JSON HELPERS =================

    private String optStringAny(
            JSONObject object,
            String... keys
    ) {

        if (object == null || keys == null) {

            return "";
        }

        for (String key : keys) {

            if (object.has(key)
                    && !object.isNull(key)) {

                String value =
                        object.optString(key, "").trim();

                if (!value.isEmpty()
                        && !"null".equalsIgnoreCase(value)) {

                    return value;
                }
            }
        }

        return "";
    }

    private String firstNonEmpty(
            String first,
            String second
    ) {

        if (first != null
                && !first.trim().isEmpty()) {

            return first.trim();
        }

        return second == null
                ? ""
                : second.trim();
    }

    // ================= ROUNDED BACKGROUND =================

    private GradientDrawable createRoundedBackground(
            int backgroundColor,
            int strokeColor,
            int radius
    ) {

        GradientDrawable drawable =
                new GradientDrawable();

        drawable.setColor(backgroundColor);

        drawable.setCornerRadius(dp(radius));

        drawable.setStroke(
                dp(1),
                strokeColor
        );

        return drawable;
    }

    // ================= SHOW KEYBOARD =================

    private void showKeyboard(EditText editText) {

        InputMethodManager manager =
                (InputMethodManager) getSystemService(
                        Context.INPUT_METHOD_SERVICE
                );

        if (manager != null) {

            manager.showSoftInput(
                    editText,
                    InputMethodManager.SHOW_IMPLICIT
            );
        }
    }

    // ================= HIDE KEYBOARD =================

    private void hideKeyboard(EditText editText) {

        InputMethodManager manager =
                (InputMethodManager) getSystemService(
                        Context.INPUT_METHOD_SERVICE
                );

        if (manager != null) {

            manager.hideSoftInputFromWindow(
                    editText.getWindowToken(),
                    0
            );
        }
    }

    // ================= TOAST =================

    private void showMessage(String message) {

        Toast.makeText(
                TransferActivity.this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    // ================= DP =================

    private int dp(int value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    // ================= DESTROY =================

    @Override
    protected void onDestroy() {

        super.onDestroy();

        executor.shutdownNow();
    }
}
