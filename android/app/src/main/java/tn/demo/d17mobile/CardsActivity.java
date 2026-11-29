
package tn.demo.d17mobile;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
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
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CardsActivity extends AppCompatActivity {

    private static final String TAG = "CardsActivity";

    private static final String CUSTOMER_ACCOUNTS_URL =
            "http://localhost:8082/api/accounts/customer/";

    // ================= COLORS =================

    private static final int COLOR_PRIMARY =
            Color.parseColor("#073AA5");

    private static final int COLOR_ACCENT =
            Color.parseColor("#1746A2");

    private static final int COLOR_DARK =
            Color.parseColor("#102B63");

    private static final int COLOR_GREEN =
            Color.parseColor("#15965B");

    private static final int COLOR_RED =
            Color.parseColor("#DC2626");

    private static final int COLOR_BORDER =
            Color.parseColor("#E2E8F0");

    private static final int COLOR_BADGE_BG =
            Color.parseColor("#E1EAFE");

    // ================= CUSTOMER DATA =================

    private long customerId = -1L;

    private String accountNumber = "";
    private String customerName = "Client D17";
    private String firstName = "";
    private String lastName = "";
    private String email = "";
    private String phone = "";
    private String currency = "TND";
    private String accountStatus = "";

    private BigDecimal balance = BigDecimal.ZERO;

    private boolean balanceAvailable = false;

    // ================= CARD STATE =================

    private boolean maskSensitive = true;
    private boolean cardFrozen = false;
    private boolean onlinePaymentsEnabled = true;
    private boolean isRefreshing = false;

    private float touchStartY = 0f;

    // ================= XML VIEWS =================

    private TextView pullBannerView;
    private TextView cardStatusBadge;
    private TextView cardNumberView;
    private TextView cardHolderView;
    private TextView cardBalanceView;
    private TextView qrPayloadView;

    private ImageView qrImageView;

    private Button btnToggleMask;
    private Button btnCopyAcc;
    private Button btnFreezeCard;
    private Button btnOnlinePayment;
    private Button btnSecurityInfo;

    private ScrollView cardsScrollView;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    // ================= ON CREATE =================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_cards);

        readIntentData();

        initViews();

        setupDesign();

        setupButtons();

        setupBottomNavigation();

        setupPullToRefresh();

        updateCardUi();

        refreshQrCode();

        refreshCardData();
    }

    // ================= INTENT DATA =================

    private void readIntentData() {

        Intent intent = getIntent();

        if (intent == null) return;

        customerId = intent.getLongExtra(
                "customerId", -1L
        );

        accountNumber = getStringExtra("accountNumber");

        if (accountNumber.isEmpty()) {

            accountNumber =
                    getStringExtra("senderAccountNumber");
        }

        firstName = getStringExtra("firstName");
        lastName = getStringExtra("lastName");
        email = getStringExtra("email");
        phone = getStringExtra("phone");

        String name = getStringExtra("customerName");

        if (name.isEmpty()) {

            name = (firstName + " " + lastName).trim();
        }

        if (!name.isEmpty()) {

            customerName = name;
        }

        String curr = getStringExtra("currency");

        if (!curr.isEmpty()) {

            currency = curr;
        }
    }

    private String getStringExtra(String key) {

        if (getIntent() == null) {

            return "";
        }

        String value = getIntent().getStringExtra(key);

        return value == null ? "" : value.trim();
    }

    // ================= INIT VIEWS =================

    private void initViews() {

        pullBannerView =
                findViewById(R.id.pullBannerView);

        cardStatusBadge =
                findViewById(R.id.cardStatusBadge);

        cardNumberView =
                findViewById(R.id.cardNumberView);

        cardHolderView =
                findViewById(R.id.cardHolderView);

        cardBalanceView =
                findViewById(R.id.cardBalanceView);

        qrPayloadView =
                findViewById(R.id.qrPayloadView);

        qrImageView =
                findViewById(R.id.qrImageView);

        btnToggleMask =
                findViewById(R.id.btnToggleMask);

        btnCopyAcc =
                findViewById(R.id.btnCopyAcc);

        btnFreezeCard =
                findViewById(R.id.btnFreezeCard);

        btnOnlinePayment =
                findViewById(R.id.btnOnlinePayment);

        btnSecurityInfo =
                findViewById(R.id.btnSecurityInfo);

        cardsScrollView =
                findViewById(R.id.cardsScrollView);
    }

    // ================= DESIGN =================

    private void setupDesign() {

        View bankCard =
                findViewById(R.id.bankCard);

        View qrCard =
                findViewById(R.id.qrCard);

        View controlsCard =
                findViewById(R.id.controlsCard);

        GradientDrawable bankBackground =
                new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        new int[]{
                                COLOR_PRIMARY,
                                COLOR_ACCENT,
                                Color.parseColor("#6347C7")
                        }
                );

        bankBackground.setCornerRadius(dp(20));

        bankCard.setBackground(bankBackground);

        qrCard.setBackground(createCardBg());

        controlsCard.setBackground(createCardBg());

        styleButton(
                btnToggleMask,
                COLOR_BADGE_BG,
                COLOR_DARK
        );

        styleButton(
                btnCopyAcc,
                COLOR_ACCENT,
                Color.WHITE
        );

        styleButton(
                btnSecurityInfo,
                Color.parseColor("#EEF2FF"),
                COLOR_ACCENT
        );
    }

    private GradientDrawable createCardBg() {

        GradientDrawable bg = new GradientDrawable();

        bg.setColor(Color.WHITE);

        bg.setCornerRadius(dp(16));

        bg.setStroke(dp(1), COLOR_BORDER);

        return bg;
    }

    private GradientDrawable roundedBackground(
            int color,
            int radius
    ) {

        GradientDrawable bg = new GradientDrawable();

        bg.setColor(color);

        bg.setCornerRadius(dp(radius));

        return bg;
    }

    private void styleButton(
            Button button,
            int backgroundColor,
            int textColor
    ) {

        button.setBackgroundTintList(null);

        button.setBackground(
                roundedBackground(backgroundColor, 10)
        );

        button.setTextColor(textColor);

        button.setAllCaps(false);
    }

    // ================= BUTTONS =================

    private void setupButtons() {

        btnToggleMask.setOnClickListener(v -> {

            maskSensitive = !maskSensitive;

            updateCardUi();

            refreshQrCode();
        });

        btnCopyAcc.setOnClickListener(v ->
                copyAccountToClipboard());

        btnFreezeCard.setOnClickListener(v ->
                showFreezeDialog());

        btnOnlinePayment.setOnClickListener(v -> {

            onlinePaymentsEnabled =
                    !onlinePaymentsEnabled;

            updateCardUi();

            showMessage(
                    "Paramètre modifié (simulation)"
            );
        });

        btnSecurityInfo.setOnClickListener(v ->
                showCardSecurityDialog());
    }

    // ================= UPDATE UI =================

    private void updateCardUi() {

        cardHolderView.setText(
                customerName.toUpperCase(Locale.ROOT)
        );

        if (maskSensitive) {

            cardBalanceView.setText(
                    "•••••• " + currency
            );

            cardNumberView.setText(
                    maskAccountNumber(accountNumber)
            );

            btnToggleMask.setText("Afficher infos");

        } else {

            cardBalanceView.setText(
                    balanceAvailable
                            ? formatAmount(balance)
                              + " " + currency
                            : "Solde indisponible"
            );

            cardNumberView.setText(
                    accountNumber.isEmpty()
                            ? "Compte indisponible"
                            : formatAccountNumber(accountNumber)
            );

            btnToggleMask.setText("Masquer infos");
        }

        updateCardStatus();

        updateOnlinePaymentButton();
    }

    // ================= CARD STATUS =================

    private void updateCardStatus() {

        if (cardFrozen) {

            cardStatusBadge.setText("GELÉE (DÉMO)");

            cardStatusBadge.setBackground(
                    roundedBackground(COLOR_RED, 8)
            );

            cardStatusBadge.setTextColor(Color.WHITE);

            btnFreezeCard.setText("Dégeler la carte");

            styleButton(
                    btnFreezeCard,
                    COLOR_GREEN,
                    Color.WHITE
            );

        } else {

            String status = accountStatus.isEmpty()
                    ? "INCONNU"
                    : accountStatus;

            cardStatusBadge.setText(status);

            cardStatusBadge.setBackground(
                    roundedBackground(
                            "ACTIVE".equalsIgnoreCase(status)
                                    ? COLOR_GREEN
                                    : COLOR_DARK,
                            8
                    )
            );

            cardStatusBadge.setTextColor(Color.WHITE);

            btnFreezeCard.setText("Geler la carte");

            styleButton(
                    btnFreezeCard,
                    COLOR_RED,
                    Color.WHITE
            );
        }
    }

    // ================= FREEZE CARD =================

    private void showFreezeDialog() {

        String title = cardFrozen
                ? "Dégeler la carte"
                : "Geler la carte";

        String message = cardFrozen
                ? "Voulez-vous dégeler la carte ?"
                : "Voulez-vous geler la carte ?";

        new AlertDialog.Builder(this)

                .setTitle(title)

                .setMessage(
                        message
                                + "\n\nSimulation locale uniquement."
                )

                .setNegativeButton("Annuler", null)

                .setPositiveButton(
                        "Confirmer",
                        (dialog, which) -> {

                            cardFrozen = !cardFrozen;

                            updateCardUi();

                            showMessage(
                                    cardFrozen
                                            ? "Carte gelée (démo)"
                                            : "Carte dégelée (démo)"
                            );
                        }
                )

                .show();
    }

    // ================= ONLINE PAYMENT =================

    private void updateOnlinePaymentButton() {

        if (onlinePaymentsEnabled) {

            btnOnlinePayment.setText(
                    "Paiement en ligne : Activé"
            );

            styleButton(
                    btnOnlinePayment,
                    COLOR_BADGE_BG,
                    COLOR_DARK
            );

        } else {

            btnOnlinePayment.setText(
                    "Paiement en ligne : Désactivé"
            );

            styleButton(
                    btnOnlinePayment,
                    Color.parseColor("#FEE2E2"),
                    COLOR_RED
            );
        }
    }

    // ================= QR CODE PREVIEW =================

    private void refreshQrCode() {

        if (maskSensitive) {

            qrImageView.setVisibility(View.GONE);

            qrPayloadView.setText(
                    "Informations masquées"
            );

            return;
        }

        if (accountNumber.isEmpty()) {

            qrImageView.setVisibility(View.GONE);

            qrPayloadView.setText(
                    "Compte indisponible"
            );

            return;
        }

        qrImageView.setVisibility(View.VISIBLE);

        qrImageView.setImageBitmap(
                generateDemoQrBitmap(400)
        );

        qrPayloadView.setText(
                "Compte : " + accountNumber
        );
    }

    // Aperçu décoratif non scannable.

    private Bitmap generateDemoQrBitmap(int size) {

        int grid = 25;

        Bitmap bitmap = Bitmap.createBitmap(
                size,
                size,
                Bitmap.Config.ARGB_8888
        );

        bitmap.eraseColor(Color.WHITE);

        Random random = new Random(17);

        int cell = size / grid;

        for (int row = 0; row < grid; row++) {

            for (int col = 0; col < grid; col++) {

                if (!random.nextBoolean()) {

                    continue;
                }

                for (int y = 0; y < cell; y++) {

                    for (int x = 0; x < cell; x++) {

                        int px = col * cell + x;
                        int py = row * cell + y;

                        if (px < size && py < size) {

                            bitmap.setPixel(
                                    px,
                                    py,
                                    COLOR_DARK
                            );
                        }
                    }
                }
            }
        }

        return bitmap;
    }

    // ================= COPY ACCOUNT =================

    private void copyAccountToClipboard() {

        if (accountNumber.isEmpty()) {

            showMessage("Compte indisponible");

            return;
        }

        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(
                        Context.CLIPBOARD_SERVICE
                );

        if (clipboard != null) {

            ClipData clip = ClipData.newPlainText(
                    "D17 Account",
                    accountNumber
            );

            clipboard.setPrimaryClip(clip);

            showMessage("Numéro de compte copié");
        }
    }

    // ================= SECURITY =================

    private void showCardSecurityDialog() {

        String info =
                "Compte : "
                        + maskAccountNumber(accountNumber)

                        + "\n\nStatut du compte : "
                        + (accountStatus.isEmpty()
                        ? "Inconnu"
                        : accountStatus)

                        + "\nCarte (simulation) : "
                        + (cardFrozen
                        ? "Gelée"
                        : "Non gelée")

                        + "\nPaiement en ligne (simulation) : "
                        + (onlinePaymentsEnabled
                        ? "Activé"
                        : "Désactivé")

                        + "\nPlafond indicatif (démo) : "
                        + "2 000,000 TND";

        new AlertDialog.Builder(this)

                .setTitle("Sécurité & Limites")

                .setMessage(info)

                .setPositiveButton("OK", null)

                .show();
    }

    // ================= PULL TO REFRESH =================

    private void setupPullToRefresh() {

        cardsScrollView.setOnTouchListener(
                (v, event) -> {

                    switch (event.getActionMasked()) {

                        case MotionEvent.ACTION_DOWN:

                            touchStartY = event.getY();

                            break;

                        case MotionEvent.ACTION_MOVE:

                            float distance =
                                    event.getY() - touchStartY;

                            if (cardsScrollView.getScrollY() <= 0
                                    && distance > dp(115)
                                    && !isRefreshing) {

                                touchStartY = event.getY();

                                refreshCardData();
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

    // ================= ACCOUNT SERVICE =================

    private void refreshCardData() {

        if (isRefreshing || executor.isShutdown()) {

            return;
        }

        if (customerId <= 0) {

            showMessage("Client non identifié");

            return;
        }

        isRefreshing = true;

        pullBannerView.setVisibility(View.VISIBLE);

        final String requestedAccount = accountNumber;

        executor.execute(() -> {

            HttpURLConnection conn = null;

            JSONObject selected = null;

            String error = null;

            try {

                URL url = new URL(
                        CUSTOMER_ACCOUNTS_URL + customerId
                );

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

                    JSONArray accounts =
                            extractAccountsArray(
                                    response.toString()
                            );

                    selected = selectAccount(
                            accounts,
                            requestedAccount
                    );

                    if (selected == null) {

                        error = "Aucun compte trouvé.";
                    }

                } else {

                    error = "Erreur serveur : "
                            + responseCode;
                }

            } catch (Exception e) {

                Log.e(
                        TAG,
                        "Erreur actualisation carte",
                        e
                );

                error =
                        "Impossible de contacter le serveur.";

            } finally {

                if (conn != null) {

                    conn.disconnect();
                }
            }

            final JSONObject finalAccount = selected;

            final String finalError = error;

            runOnUiThread(() -> {

                if (isFinishing() || isDestroyed()) {

                    return;
                }

                isRefreshing = false;

                pullBannerView.setVisibility(View.GONE);

                if (finalError != null) {

                    balanceAvailable = false;

                    accountStatus = "";

                    updateCardUi();

                    refreshQrCode();

                    showMessage(finalError);

                    return;
                }

                if (finalAccount != null) {

                    applyAccountData(finalAccount);
                }

                updateCardUi();

                refreshQrCode();
            });
        });
    }

    // ================= SELECT ACCOUNT =================

    private JSONObject selectAccount(
            JSONArray accounts,
            String requestedAccount
    ) {

        JSONObject firstAccount = null;

        JSONObject activeAccount = null;

        for (int i = 0; i < accounts.length(); i++) {

            JSONObject account =
                    accounts.optJSONObject(i);

            if (account == null) continue;

            if (firstAccount == null) {

                firstAccount = account;
            }

            String number = account.optString(
                    "accountNumber", ""
            );

            if (!requestedAccount.isEmpty()
                    && requestedAccount.equalsIgnoreCase(number)) {

                return account;
            }

            String status = account.optString(
                    "status", ""
            );

            if (activeAccount == null
                    && "ACTIVE".equalsIgnoreCase(status)) {

                activeAccount = account;
            }
        }

        if (!requestedAccount.isEmpty()) {

            return null;
        }

        return activeAccount != null
                ? activeAccount
                : firstAccount;
    }

    // ================= APPLY ACCOUNT DATA =================

    private void applyAccountData(JSONObject account) {

        accountNumber = account.optString(
                "accountNumber",
                accountNumber
        );

        currency = account.optString(
                "currency",
                currency
        );

        accountStatus = account.optString(
                "status",
                ""
        );

        String rawBalance = account.optString(
                "balance",
                ""
        );

        balanceAvailable = false;

        try {

            balance = new BigDecimal(
                    rawBalance
                            .replace(" ", "")
                            .replace(",", ".")
            );

            balanceAvailable = true;

        } catch (Exception e) {

            Log.e(TAG, "Solde invalide", e);
        }
    }

    // ================= JSON PARSING =================

    private JSONArray extractAccountsArray(
            String raw
    ) throws org.json.JSONException {

        String data = raw.trim();

        if (data.startsWith("[")) {

            return new JSONArray(data);
        }

        if (data.startsWith("{")) {

            JSONObject object =
                    new JSONObject(data);

            String[] keys = {
                    "accounts",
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

            if (object.has("accountNumber")) {

                JSONArray array = new JSONArray();

                array.put(object);

                return array;
            }
        }

        throw new org.json.JSONException(
                "Format de comptes non reconnu"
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
                refreshCardData());

        // TRANSFER

        transferTab.setOnClickListener(v ->
                navigateTo(TransferActivity.class));

        // HISTORY

        historyTab.setOnClickListener(v ->
                navigateTo(HistoryActivity.class));

        // PROFILE

        profileTab.setOnClickListener(v ->
                navigateTo(ProfileActivity.class));
    }

    // ================= NAVIGATION =================

    private void navigateTo(Class<?> destination) {

        Intent intent = new Intent(
                CardsActivity.this,
                destination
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

        intent.putExtra(
                "customerName",
                customerName
        );

        intent.putExtra(
                "firstName",
                firstName
        );

        intent.putExtra(
                "lastName",
                lastName
        );

        intent.putExtra(
                "email",
                email
        );

        intent.putExtra(
                "phone",
                phone
        );

        intent.putExtra(
                "currency",
                currency
        );

        if (balanceAvailable) {

            intent.putExtra(
                    "balance",
                    balance.toPlainString()
            );
        }

        startActivity(intent);

        finish();
    }

    // ================= MASK ACCOUNT =================

    private String maskAccountNumber(String raw) {

        if (raw == null || raw.length() < 4) {

            return "•••• •••• ••••";
        }

        String last4 = raw.substring(
                raw.length() - 4
        );

        return "•••• •••• " + last4;
    }

    // ================= FORMAT ACCOUNT =================

    private String formatAccountNumber(String raw) {

        String clean = raw.replaceAll("\\s+", "");

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < clean.length(); i++) {

            if (i > 0 && i % 4 == 0) {

                result.append(" ");
            }

            result.append(clean.charAt(i));
        }

        return result.toString();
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
