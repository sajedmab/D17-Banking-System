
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
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DashboardActivity extends AppCompatActivity {

    private static final String TAG = "DashboardActivity";

    private static final String CUSTOMER_URL =
            ApiClient.CUSTOMER_URL;

    private static final String CUSTOMER_ACCOUNTS_URL =
            ApiClient.ACCOUNT_URL + "/customer/";

    private static final String TRANSACTIONS_URL =
            ApiClient.TRANSACTION_URL;

    private TextView welcomeText;
    private TextView emailText;
    private TextView balanceText;
    private TextView profileAvatar;

    private TextView homeTab;
    private TextView cardsTab;
    private TextView transferTab;
    private TextView historyTab;
    private TextView profileTab;

    private View actionTransfer;
    private View actionCards;
    private View actionHistory;
    private View seeAllTransactions;

    private LinearLayout recentTransactionsContainer;
    private ScrollView mainScrollView;

    private long customerId;

    private String firstName = "";
    private String lastName = "";
    private String email = "";

    private String activeAccountNumber;

    private BigDecimal activeBalance = BigDecimal.ZERO;

    private String activeCurrency = "TND";

    private boolean isRefreshing = false;
    private float downY = 0f;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final ActivityResultLauncher<Intent> transferLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK) {
                            refreshDashboardData();
                        }
                    }
            );

    // ==========================================
    // ON CREATE
    // ==========================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_dashboard);

        initializeViews();

        receiveIntentData();

        updateCustomerUI();

        setupNavigation();

        mainScrollView = findScrollView(
                findViewById(android.R.id.content)
        );

        setupPullToRefreshOnScrollView();

        if (balanceText != null) {
            balanceText.setText("Chargement...");
        }

        recentTransactionsContainer =
                findRecentTransactionsContainer();

        if (recentTransactionsContainer != null) {
            recentTransactionsContainer.removeAllViews();
        }
    }

    // ==========================================
    // INITIALIZE VIEWS
    // ==========================================

    private void initializeViews() {

        welcomeText = findViewById(R.id.welcomeText);
        emailText = findViewById(R.id.emailText);
        balanceText = findViewById(R.id.balanceText);

        homeTab = findViewById(R.id.homeTab);
        cardsTab = findViewById(R.id.cardsTab);
        transferTab = findViewById(R.id.transferTab);
        historyTab = findViewById(R.id.historyTab);
        profileTab = findViewById(R.id.profileTab);

        actionTransfer = findViewById(R.id.actionTransfer);
        actionCards = findViewById(R.id.actionCards);
        actionHistory = findViewById(R.id.actionHistory);

        seeAllTransactions =
                findViewById(R.id.seeAllTransactions);

        int avatarId = getResources().getIdentifier(
                "profileAvatar",
                "id",
                getPackageName()
        );

        if (avatarId != 0) {

            View avatarView = findViewById(avatarId);

            if (avatarView instanceof TextView) {
                profileAvatar = (TextView) avatarView;
            }

            if (avatarView != null) {
                avatarView.setOnClickListener(
                        v -> openProfileScreen()
                );
            }
        }
    }

    // ==========================================
    // RECEIVE INTENT DATA
    // ==========================================

    private void receiveIntentData() {

        Intent intent = getIntent();

        customerId = intent.getLongExtra(
                "customerId",
                -1L
        );

        firstName = safeString(
                intent.getStringExtra("firstName")
        );

        lastName = safeString(
                intent.getStringExtra("lastName")
        );

        email = safeString(
                intent.getStringExtra("email")
        );

        activeAccountNumber = safeString(
                intent.getStringExtra("accountNumber")
        );
    }

    // ==========================================
    // UPDATE CUSTOMER UI
    // ==========================================

    private void updateCustomerUI() {

        String fullName =
                (firstName + " " + lastName).trim();

        if (welcomeText != null) {

            if (fullName.isEmpty()) {
                welcomeText.setText("Bonjour");
            } else {
                welcomeText.setText(
                        "Bonjour, " + fullName
                );
            }
        }

        if (emailText != null) {
            emailText.setText(email);
        }

        if (profileAvatar != null) {

            String initial = "U";

            if (!firstName.isEmpty()) {

                initial = firstName
                        .substring(0, 1)
                        .toUpperCase(Locale.ROOT);

            } else if (!lastName.isEmpty()) {

                initial = lastName
                        .substring(0, 1)
                        .toUpperCase(Locale.ROOT);
            }

            profileAvatar.setText(initial);
        }
    }

    // ==========================================
    // NAVIGATION
    // ==========================================

    private void setupNavigation() {

        if (homeTab != null) {
            homeTab.setOnClickListener(
                    v -> refreshDashboardData()
            );
        }

        if (cardsTab != null) {
            cardsTab.setOnClickListener(
                    v -> openCardsScreen()
            );
        }

        if (transferTab != null) {
            transferTab.setOnClickListener(
                    v -> openTransferScreen()
            );
        }

        if (historyTab != null) {
            historyTab.setOnClickListener(
                    v -> openHistoryScreen()
            );
        }

        if (profileTab != null) {
            profileTab.setOnClickListener(
                    v -> openProfileScreen()
            );
        }

        if (actionTransfer != null) {
            actionTransfer.setOnClickListener(
                    v -> openTransferScreen()
            );
        }

        if (actionCards != null) {
            actionCards.setOnClickListener(
                    v -> openCardsScreen()
            );
        }

        if (actionHistory != null) {
            actionHistory.setOnClickListener(
                    v -> openHistoryScreen()
            );
        }

        if (seeAllTransactions != null) {
            seeAllTransactions.setOnClickListener(
                    v -> openHistoryScreen()
            );
        }
    }

    // ==========================================
    // ON RESUME
    // ==========================================

    @Override
    protected void onResume() {

        super.onResume();

        refreshDashboardData();
    }

    // ==========================================
    // REFRESH DASHBOARD
    // ==========================================

    private void refreshDashboardData() {

        if (isRefreshing || executor.isShutdown()) {
            return;
        }

        if (customerId <= 0) {

            Log.e(TAG, "Customer ID invalide");

            if (balanceText != null) {
                balanceText.setText("Indisponible");
            }

            renderEmptyTransactions();

            showMessage("Session client invalide");

            return;
        }

        isRefreshing = true;

        executor.execute(() -> {

            try {

                // 1. Load customer information
                loadCustomerProfile();

                // 2. Load account and balance
                String accountNumber =
                        loadCustomerAccount();

                // 3. Load transactions
                fetchAndRenderTransactions(
                        accountNumber
                );

            } catch (Exception e) {

                Log.e(
                        TAG,
                        "Erreur actualisation dashboard",
                        e
                );

            } finally {

                stopRefreshing();
            }
        });
    }

    private void stopRefreshing() {

        runOnUiThread(() -> isRefreshing = false);
    }

    // ==========================================
    // LOAD CUSTOMER PROFILE FROM DATABASE
    // ==========================================

    private void loadCustomerProfile() {

        HttpURLConnection connection = null;

        try {

            URL url = new URL(
                    CUSTOMER_URL + "/" + customerId
            );

            connection = openGetConnection(url);

            int responseCode =
                    connection.getResponseCode();

            if (responseCode == 200) {

                String response =
                        readStream(connection);

                JSONObject customer =
                        new JSONObject(response);

                String loadedFirstName = optAny(
                        customer,
                        "firstName",
                        "first_name",
                        "prenom"
                );

                String loadedLastName = optAny(
                        customer,
                        "lastName",
                        "last_name",
                        "nom"
                );

                String loadedEmail = optAny(
                        customer,
                        "email"
                );

                runOnUiThread(() -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    firstName = loadedFirstName;
                    lastName = loadedLastName;
                    email = loadedEmail;

                    updateCustomerUI();
                });

                Log.d(
                        TAG,
                        "Profil client chargé avec succès"
                );

            } else {

                Log.e(
                        TAG,
                        "Customer API HTTP " + responseCode
                );
            }

        } catch (Exception e) {

            Log.e(
                    TAG,
                    "Erreur chargement profil client",
                    e
            );

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    // ==========================================
    // LOAD CUSTOMER ACCOUNT
    // ==========================================

    private String loadCustomerAccount() {

        HttpURLConnection connection = null;

        try {

            URL url = new URL(
                    CUSTOMER_ACCOUNTS_URL + customerId
            );

            connection = openGetConnection(url);

            if (connection.getResponseCode() == 200) {

                String response =
                        readStream(connection);

                JSONArray accounts =
                        extractArray(response, "accounts");

                if (accounts != null) {

                    for (int i = 0;
                         i < accounts.length();
                         i++) {

                        JSONObject account =
                                accounts.optJSONObject(i);

                        if (account == null) {
                            continue;
                        }

                        String status =
                                optAny(account, "status");

                        if (!"ACTIVE".equalsIgnoreCase(status)) {
                            continue;
                        }

                        String accountNumber = optAny(
                                account,
                                "accountNumber",
                                "account_number",
                                "number",
                                "rib"
                        );

                        if (accountNumber.isEmpty()) {
                            continue;
                        }

                        String currency = optAny(
                                account,
                                "currency",
                                "devise"
                        );

                        if (currency.isEmpty()) {
                            currency = "TND";
                        }

                        String rawBalance = optAny(
                                account,
                                "balance",
                                "solde",
                                "amount"
                        );

                        BigDecimal balance =
                                parseAmount(rawBalance);

                        final String finalAccount =
                                accountNumber;

                        final String finalCurrency =
                                currency;

                        final BigDecimal finalBalance =
                                balance;

                        runOnUiThread(() -> {

                            if (isFinishing() || isDestroyed()) {
                                return;
                            }

                            activeAccountNumber =
                                    finalAccount;

                            activeCurrency =
                                    finalCurrency;

                            activeBalance =
                                    finalBalance;

                            if (balanceText != null) {

                                balanceText.setText(
                                        formatAmount(finalBalance)
                                                + " "
                                                + finalCurrency
                                );
                            }
                        });

                        return accountNumber;
                    }
                }
            }

        } catch (Exception e) {

            Log.e(
                    TAG,
                    "Erreur chargement compte",
                    e
            );

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }

        runOnUiThread(() -> {

            activeAccountNumber = "";
            activeBalance = BigDecimal.ZERO;

            if (balanceText != null) {
                balanceText.setText("Indisponible");
            }
        });

        return "";
    }

    // ==========================================
    // FETCH TRANSACTIONS
    // ==========================================

    private void fetchAndRenderTransactions(
            String accountFilter
    ) {

        if (accountFilter == null ||
                accountFilter.trim().isEmpty()) {

            runOnUiThread(
                    this::renderEmptyTransactions
            );

            return;
        }

        HttpURLConnection connection = null;

        try {

            URL url = new URL(TRANSACTIONS_URL);

            connection = openGetConnection(url);

            if (connection.getResponseCode() != 200) {

                runOnUiThread(
                        this::renderEmptyTransactions
                );

                return;
            }

            String response =
                    readStream(connection);

            JSONArray allTransactions =
                    extractArray(
                            response,
                            "transactions"
                    );

            if (allTransactions == null) {
                allTransactions = new JSONArray();
            }

            List<JSONObject> matchedTransactions =
                    new ArrayList<>();

            String myAccount =
                    accountFilter.trim();

            for (int i = 0;
                 i < allTransactions.length();
                 i++) {

                JSONObject transaction =
                        allTransactions.optJSONObject(i);

                if (transaction == null) {
                    continue;
                }

                String fromAccount = optAny(
                        transaction,
                        "accountNumber",
                        "account_number",
                        "senderAccountNumber",
                        "senderAccount",
                        "sourceAccount",
                        "fromAccount"
                );

                String toAccount = optAny(
                        transaction,
                        "recipientAccountNumber",
                        "recipient_account_number",
                        "receiverAccountNumber",
                        "receiverAccount",
                        "destinationAccount",
                        "toAccount"
                );

                boolean isMyTransaction =
                        myAccount.equalsIgnoreCase(fromAccount)
                                ||
                                myAccount.equalsIgnoreCase(toAccount);

                if (isMyTransaction) {

                    matchedTransactions.add(
                            transaction
                    );
                }
            }

            // Newest transactions first

            matchedTransactions.sort((a, b) -> {

                String dateA = optAny(
                        a,
                        "createdAt",
                        "created_at",
                        "timestamp",
                        "date"
                );

                String dateB = optAny(
                        b,
                        "createdAt",
                        "created_at",
                        "timestamp",
                        "date"
                );

                return dateB.compareTo(dateA);
            });

            JSONArray filteredTransactions =
                    new JSONArray();

            for (JSONObject transaction :
                    matchedTransactions) {

                filteredTransactions.put(
                        transaction
                );
            }

            runOnUiThread(() -> {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                renderTransactionsList(
                        filteredTransactions,
                        myAccount
                );
            });

        } catch (Exception e) {

            Log.e(
                    TAG,
                    "Erreur chargement transactions",
                    e
            );

            runOnUiThread(
                    this::renderEmptyTransactions
            );

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    // ==========================================
    // RENDER TRANSACTIONS
    // ==========================================

    private void renderTransactionsList(
            JSONArray transactions,
            String myAccount
    ) {

        LinearLayout container =
                ensureContainer();

        if (container == null) {
            return;
        }

        container.removeAllViews();

        if (transactions == null ||
                transactions.length() == 0) {

            renderEmptyTransactions();

            return;
        }

        int maxItems = Math.min(
                transactions.length(),
                10
        );

        for (int i = 0; i < maxItems; i++) {

            JSONObject transaction =
                    transactions.optJSONObject(i);

            if (transaction == null) {
                continue;
            }

            View transactionCard =
                    createTransactionCard(
                            transaction,
                            myAccount
                    );

            container.addView(transactionCard);
        }
    }

    // ==========================================
    // CREATE TRANSACTION CARD
    // ==========================================

    private View createTransactionCard(
            JSONObject transaction,
            String myAccount
    ) {

        int green = Color.rgb(22, 163, 74);
        int red = Color.rgb(220, 38, 38);
        int dark = Color.rgb(25, 35, 55);
        int gray = Color.rgb(110, 120, 140);
        int border = Color.rgb(226, 232, 240);

        String reference = optAny(
                transaction,
                "transactionReference",
                "transaction_reference",
                "reference"
        );

        String type = optAny(
                transaction,
                "type",
                "operationType",
                "operation"
        );

        String fromAccount = optAny(
                transaction,
                "accountNumber",
                "account_number",
                "senderAccountNumber",
                "senderAccount",
                "sourceAccount",
                "fromAccount"
        );

        String toAccount = optAny(
                transaction,
                "recipientAccountNumber",
                "recipient_account_number",
                "receiverAccountNumber",
                "receiverAccount",
                "destinationAccount",
                "toAccount"
        );

        String currency = optAny(
                transaction,
                "currency"
        );

        if (currency.isEmpty()) {
            currency = "TND";
        }

        String createdAt = optAny(
                transaction,
                "createdAt",
                "created_at",
                "timestamp",
                "date"
        );

        BigDecimal amount = parseAmount(
                optAny(transaction, "amount")
        );

        String upperType =
                type.toUpperCase(Locale.ROOT);

        boolean isDeposit =
                "DEPOT".equals(upperType)
                        ||
                        "DEPOSIT".equals(upperType);

        boolean isWithdrawal =
                "RETRAIT".equals(upperType)
                        ||
                        "WITHDRAWAL".equals(upperType);

        boolean isOutgoing =
                isWithdrawal
                        ||
                        (!isDeposit
                                && myAccount != null
                                && myAccount.equalsIgnoreCase(
                                fromAccount
                        ));

        String title;

        if (isDeposit) {

            title = "Dépôt";

        } else if (isWithdrawal) {

            title = "Retrait";

        } else if (isOutgoing) {

            title = "Virement envoyé";

        } else {

            title = "Virement reçu";
        }

        if (!reference.isEmpty()) {

            title += " • " + reference;
        }

        String subtitle;

        if (!createdAt.isEmpty()) {

            subtitle = formatTransactionDate(
                    createdAt
            );

        } else if (isDeposit) {

            subtitle = "Admin";

        } else if (isOutgoing) {

            subtitle = "Vers " + toAccount;

        } else {

            subtitle = "De " + fromAccount;
        }

        // Main card

        LinearLayout card =
                new LinearLayout(this);

        card.setOrientation(
                LinearLayout.HORIZONTAL
        );

        card.setGravity(
                Gravity.CENTER_VERTICAL
        );

        card.setPadding(
                dp(14),
                dp(12),
                dp(14),
                dp(12)
        );

        GradientDrawable cardBackground =
                new GradientDrawable();

        cardBackground.setColor(Color.WHITE);

        cardBackground.setCornerRadius(dp(14));

        cardBackground.setStroke(
                dp(1),
                border
        );

        card.setBackground(cardBackground);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.topMargin = dp(8);

        card.setLayoutParams(cardParams);

        // Transaction icon

        TextView iconText =
                new TextView(this);

        iconText.setText(
                isOutgoing ? "↗" : "↙"
        );

        iconText.setTextSize(20);

        iconText.setTextColor(
                isOutgoing ? red : green
        );

        iconText.setTypeface(
                null,
                Typeface.BOLD
        );

        iconText.setGravity(Gravity.CENTER);

        GradientDrawable iconBackground =
                new GradientDrawable();

        iconBackground.setColor(
                isOutgoing
                        ? Color.rgb(254, 242, 242)
                        : Color.rgb(240, 253, 244)
        );

        iconBackground.setCornerRadius(dp(22));

        iconText.setBackground(iconBackground);

        iconText.setLayoutParams(
                new LinearLayout.LayoutParams(
                        dp(44),
                        dp(44)
                )
        );

        // Text column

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

        TextView titleText =
                new TextView(this);

        titleText.setText(title);
        titleText.setTextSize(14);
        titleText.setTextColor(dark);

        titleText.setTypeface(
                null,
                Typeface.BOLD
        );

        titleText.setMaxLines(1);

        TextView subtitleText =
                new TextView(this);

        subtitleText.setText(subtitle);
        subtitleText.setTextSize(12);
        subtitleText.setTextColor(gray);
        subtitleText.setMaxLines(1);

        textColumn.addView(titleText);
        textColumn.addView(subtitleText);

        // Amount

        TextView amountText =
                new TextView(this);

        String prefix =
                isOutgoing ? "- " : "+ ";

        amountText.setText(
                prefix
                        + formatAmount(amount.abs())
                        + " "
                        + currency
        );

        amountText.setTextSize(14);

        amountText.setTypeface(
                null,
                Typeface.BOLD
        );

        amountText.setTextColor(
                isOutgoing ? red : green
        );

        card.addView(iconText);
        card.addView(textColumn);
        card.addView(amountText);

        return card;
    }

    // ==========================================
    // EMPTY TRANSACTIONS
    // ==========================================

    private void renderEmptyTransactions() {

        LinearLayout container =
                ensureContainer();

        if (container == null) {
            return;
        }

        container.removeAllViews();

        TextView emptyText =
                new TextView(this);

        emptyText.setText(
                "Aucune transaction disponible"
        );

        emptyText.setTextSize(14);

        emptyText.setTextColor(
                Color.rgb(110, 120, 140)
        );

        emptyText.setGravity(Gravity.CENTER);

        emptyText.setPadding(
                dp(16),
                dp(24),
                dp(16),
                dp(24)
        );

        container.addView(emptyText);
    }

    // ==========================================
    // FIND TRANSACTIONS CONTAINER
    // ==========================================

    private LinearLayout ensureContainer() {

        if (recentTransactionsContainer == null) {

            recentTransactionsContainer =
                    findRecentTransactionsContainer();
        }

        return recentTransactionsContainer;
    }

    private LinearLayout findRecentTransactionsContainer() {

        String[] possibleIds = {

                "recentTransactionsContainer",
                "recentTransactionsList"
        };

        for (String name : possibleIds) {

            int id = getResources().getIdentifier(
                    name,
                    "id",
                    getPackageName()
            );

            if (id != 0) {

                View view = findViewById(id);

                if (view instanceof LinearLayout) {

                    return (LinearLayout) view;
                }
            }
        }

        View root =
                findViewById(android.R.id.content);

        if (root instanceof ViewGroup) {

            return findContainerAfterRecentLabel(
                    (ViewGroup) root
            );
        }

        return null;
    }

    private LinearLayout findContainerAfterRecentLabel(
            ViewGroup group
    ) {

        for (int i = 0;
             i < group.getChildCount();
             i++) {

            View child = group.getChildAt(i);

            if (child instanceof TextView) {

                CharSequence text =
                        ((TextView) child).getText();

                if (text != null) {

                    String value = text.toString()
                            .toLowerCase(Locale.ROOT);

                    if (value.contains("recent transactions")
                            ||
                            value.contains("transactions récentes")) {

                        if (i + 1 < group.getChildCount()
                                &&
                                group.getChildAt(i + 1)
                                        instanceof LinearLayout) {

                            return (LinearLayout)
                                    group.getChildAt(i + 1);
                        }

                        if (group instanceof LinearLayout) {

                            LinearLayout container =
                                    new LinearLayout(this);

                            container.setOrientation(
                                    LinearLayout.VERTICAL
                            );

                            group.addView(
                                    container,
                                    i + 1
                            );

                            return container;
                        }
                    }
                }
            }

            if (child instanceof ViewGroup) {

                LinearLayout nested =
                        findContainerAfterRecentLabel(
                                (ViewGroup) child
                        );

                if (nested != null) {
                    return nested;
                }
            }
        }

        return null;
    }

    // ==========================================
    // PULL TO REFRESH
    // ==========================================

    private ScrollView findScrollView(View root) {

        if (root instanceof ScrollView) {

            return (ScrollView) root;
        }

        if (root instanceof ViewGroup) {

            ViewGroup group =
                    (ViewGroup) root;

            for (int i = 0;
                 i < group.getChildCount();
                 i++) {

                ScrollView found =
                        findScrollView(
                                group.getChildAt(i)
                        );

                if (found != null) {
                    return found;
                }
            }
        }

        return null;
    }

    private void setupPullToRefreshOnScrollView() {

        if (mainScrollView == null) {
            return;
        }

        mainScrollView.setOnTouchListener(
                (view, event) -> {

                    switch (event.getActionMasked()) {

                        case MotionEvent.ACTION_DOWN:

                            downY = event.getY();

                            break;

                        case MotionEvent.ACTION_MOVE:

                            float deltaY =
                                    event.getY() - downY;

                            if (mainScrollView.getScrollY() <= 0
                                    &&
                                    deltaY > dp(120)
                                    &&
                                    !isRefreshing) {

                                downY = event.getY();

                                refreshDashboardData();
                            }

                            break;

                        default:
                            break;
                    }

                    return false;
                }
        );
    }

    // ==========================================
    // OPEN CARDS
    // ==========================================

    private void openCardsScreen() {

        if (!hasValidCustomer()) {
            return;
        }

        Intent intent = new Intent(
                DashboardActivity.this,
                CardsActivity.class
        );

        addCustomerExtras(intent);

        intent.putExtra(
                "customerName",
                (firstName + " " + lastName).trim()
        );

        intent.putExtra(
                "balance",
                activeBalance.toPlainString()
        );

        intent.putExtra(
                "currency",
                activeCurrency
        );

        startActivity(intent);
    }

    // ==========================================
    // OPEN PROFILE
    // ==========================================

    private void openProfileScreen() {

        if (!hasValidCustomer()) {
            return;
        }

        Intent intent = new Intent(
                DashboardActivity.this,
                ProfileActivity.class
        );

        addCustomerExtras(intent);

        startActivity(intent);
    }

    // ==========================================
    // OPEN TRANSFER
    // ==========================================

    private void openTransferScreen() {

        if (!hasValidCustomer()) {
            return;
        }

        if (activeAccountNumber == null
                ||
                activeAccountNumber.isBlank()) {

            showMessage(
                    "Aucun compte actif disponible"
            );

            return;
        }

        Intent intent = new Intent(
                DashboardActivity.this,
                TransferActivity.class
        );

        addCustomerExtras(intent);

        intent.putExtra(
                "senderAccountNumber",
                activeAccountNumber
        );

        transferLauncher.launch(intent);
    }

    // ==========================================
    // OPEN HISTORY
    // ==========================================

    private void openHistoryScreen() {

        if (!hasValidCustomer()) {
            return;
        }

        if (activeAccountNumber == null
                ||
                activeAccountNumber.isBlank()) {

            showMessage(
                    "Aucun compte actif disponible"
            );

            return;
        }

        Intent intent = new Intent(
                DashboardActivity.this,
                HistoryActivity.class
        );

        addCustomerExtras(intent);

        startActivity(intent);
    }

    // ==========================================
    // CUSTOMER EXTRAS
    // ==========================================

    private void addCustomerExtras(Intent intent) {

        intent.putExtra(
                "customerId",
                customerId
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
                "customerName",
                (firstName + " " + lastName).trim()
        );

        if (activeAccountNumber != null
                &&
                !activeAccountNumber.isBlank()) {

            intent.putExtra(
                    "accountNumber",
                    activeAccountNumber
            );
        }
    }

    private boolean hasValidCustomer() {

        if (customerId <= 0) {

            showMessage(
                    "Session client invalide"
            );

            return false;
        }

        return true;
    }

    // ==========================================
    // HTTP CONNECTION
    // ==========================================

    private HttpURLConnection openGetConnection(
            URL url
    ) throws Exception {

        HttpURLConnection connection =
                (HttpURLConnection)
                        url.openConnection();

        connection.setRequestMethod("GET");

        connection.setRequestProperty(
                "Accept",
                "application/json"
        );

        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);

        return connection;
    }

    // ==========================================
    // READ RESPONSE
    // ==========================================

    private String readStream(
            HttpURLConnection connection
    ) throws Exception {

        StringBuilder response =
                new StringBuilder();

        try (BufferedReader reader =
                     new BufferedReader(
                             new InputStreamReader(
                                     connection.getInputStream(),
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

    // ==========================================
    // EXTRACT JSON ARRAY
    // ==========================================

    private JSONArray extractArray(
            String rawJson,
            String preferredKey
    ) {

        if (rawJson == null ||
                rawJson.trim().isEmpty()) {

            return null;
        }

        try {

            String json = rawJson.trim();

            if (json.startsWith("[")) {

                return new JSONArray(json);
            }

            if (json.startsWith("{")) {

                JSONObject object =
                        new JSONObject(json);

                if (preferredKey != null) {

                    JSONArray preferred =
                            object.optJSONArray(
                                    preferredKey
                            );

                    if (preferred != null) {
                        return preferred;
                    }
                }

                String[] keys = {

                        "transactions",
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
            }

        } catch (Exception e) {

            Log.e(
                    TAG,
                    "Erreur parsing JSON",
                    e
            );
        }

        return null;
    }

    // ==========================================
    // JSON VALUE
    // ==========================================

    private String optAny(
            JSONObject object,
            String... keys
    ) {

        if (object == null || keys == null) {
            return "";
        }

        for (String key : keys) {

            if (object.has(key)
                    &&
                    !object.isNull(key)) {

                String value =
                        object.optString(
                                key,
                                ""
                        ).trim();

                if (!value.isEmpty()
                        &&
                        !"null".equalsIgnoreCase(value)) {

                    return value;
                }
            }
        }

        return "";
    }

    // ==========================================
    // FORMAT AMOUNT
    // ==========================================

    private BigDecimal parseAmount(String value) {

        try {

            if (value == null ||
                    value.isBlank()) {

                return BigDecimal.ZERO;
            }

            return new BigDecimal(
                    value.replace(" ", "")
                            .replace(",", ".")
            );

        } catch (Exception e) {

            Log.e(TAG, "Montant invalide", e);

            return BigDecimal.ZERO;
        }
    }

    private String formatAmount(BigDecimal amount) {

        DecimalFormatSymbols symbols =
                new DecimalFormatSymbols(
                        Locale.FRANCE
                );

        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');

        DecimalFormat formatter =
                new DecimalFormat(
                        "#,##0.000",
                        symbols
                );

        return formatter.format(amount);
    }

    // ==========================================
    // FORMAT DATE
    // ==========================================

    private String formatTransactionDate(
            String date
    ) {

        if (date == null || date.isEmpty()) {
            return "";
        }

        try {

            String cleanDate =
                    date.replace("T", " ");

            if (cleanDate.length() >= 16) {

                return cleanDate.substring(
                        0,
                        16
                );
            }

            return cleanDate;

        } catch (Exception e) {

            return date;
        }
    }

    // ==========================================
    // UTILITIES
    // ==========================================

    private String safeString(String value) {

        return value == null
                ? ""
                : value.trim();
    }

    private int dp(int value) {

        return (int) (
                value
                        *
                        getResources()
                                .getDisplayMetrics()
                                .density
        );
    }

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    // ==========================================
    // ON DESTROY
    // ==========================================

    @Override
    protected void onDestroy() {

        executor.shutdownNow();

        super.onDestroy();
    }
}
