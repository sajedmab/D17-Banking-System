
package tn.demo.d17mobile;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ProfileActivity extends AppCompatActivity {

    private static final String TAG = "ProfileActivity";

    private static final String PREFS_NAME =
            "d17_profile_prefs";

    private static final String CUSTOMER_URL =
            "http://localhost:8081/api/customers/";

    // ================= COLORS =================

    private static final int COLOR_BG =
            Color.parseColor("#F1F5FC");

    private static final int COLOR_PRIMARY =
            Color.parseColor("#073AA5");

    private static final int COLOR_ACCENT =
            Color.parseColor("#1746A2");

    private static final int COLOR_BORDER =
            Color.parseColor("#E2E8F0");

    private static final int COLOR_BADGE_BG =
            Color.parseColor("#E1EAFE");

    private static final int COLOR_RED =
            Color.parseColor("#DC2626");

    // ================= CUSTOMER DATA =================

    private long customerId = -1L;

    private String accountNumber = "";
    private String firstName = "";
    private String lastName = "";
    private String phone = "";
    private String email = "";

    private boolean isRefreshing = false;
    private boolean isSaving = false;

    private float touchStartY = 0f;

    // ================= VIEWS =================

    private TextView pullBannerView;
    private TextView headerNameView;
    private TextView headerEmailView;
    private TextView avatarInitialView;

    private ImageView avatarImageView;

    private EditText firstNameInput;
    private EditText lastNameInput;
    private EditText phoneInput;
    private EditText emailInput;

    private Button pickPhotoButton;
    private Button saveButton;
    private Button logoutButton;

    private ScrollView profileScrollView;

    // ================= NAVBAR =================

    private TextView homeTab;
    private TextView cardsTab;
    private TextView transferTab;
    private TextView historyTab;
    private TextView profileTab;

    // ================= EXECUTOR =================

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    // ================= IMAGE PICKER =================

    private final ActivityResultLauncher<String>
            pickImageLauncher = registerForActivityResult(

            new ActivityResultContracts.GetContent(),

            this::handleSelectedImageUri
    );

    // ================= ON CREATE =================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_profile);

        loadUserDataFromIntentAndPrefs();

        if (customerId <= 0) {

            performLogout();

            return;
        }

        initViews();

        setupDesign();

        setupButtons();

        setupBottomNavbar();

        setupPullToRefresh();

        updateProfileFields();

        bindSavedAvatarIfExists();

        // Actualisation automatique sans Toast
        refreshProfileData();
    }

    // ================= INIT VIEWS =================

    private void initViews() {

        pullBannerView =
                findViewById(R.id.pullBannerView);

        headerNameView =
                findViewById(R.id.headerNameView);

        headerEmailView =
                findViewById(R.id.headerEmailView);

        avatarInitialView =
                findViewById(R.id.avatarInitialView);

        avatarImageView =
                findViewById(R.id.avatarImageView);

        firstNameInput =
                findViewById(R.id.firstNameInput);

        lastNameInput =
                findViewById(R.id.lastNameInput);

        phoneInput =
                findViewById(R.id.phoneInput);

        emailInput =
                findViewById(R.id.emailInput);

        pickPhotoButton =
                findViewById(R.id.pickPhotoButton);

        saveButton =
                findViewById(R.id.saveButton);

        logoutButton =
                findViewById(R.id.logoutButton);

        profileScrollView =
                findViewById(R.id.profileScrollView);

        homeTab =
                findViewById(R.id.homeTab);

        cardsTab =
                findViewById(R.id.cardsTab);

        transferTab =
                findViewById(R.id.transferTab);

        historyTab =
                findViewById(R.id.historyTab);

        profileTab =
                findViewById(R.id.profileTab);
    }

    // ================= DESIGN =================

    private void setupDesign() {

        View avatarBox =
                findViewById(R.id.avatarBox);

        View avatarCard =
                findViewById(R.id.avatarCard);

        View detailsCard =
                findViewById(R.id.detailsCard);

        View logoutCard =
                findViewById(R.id.logoutCard);

        GradientDrawable avatarBackground =
                new GradientDrawable();

        avatarBackground.setShape(
                GradientDrawable.OVAL
        );

        avatarBackground.setColor(
                Color.parseColor("#2456B5")
        );

        avatarBox.setBackground(
                avatarBackground
        );

        // Circular avatar

        avatarImageView.setClipToOutline(true);

        avatarImageView.setOutlineProvider(
                new ViewOutlineProvider() {

                    @Override
                    public void getOutline(
                            View view,
                            Outline outline
                    ) {

                        outline.setOval(
                                0,
                                0,
                                view.getWidth(),
                                view.getHeight()
                        );
                    }
                }
        );

        // Rounded cards

        avatarCard.setBackground(createCardBg());

        detailsCard.setBackground(createCardBg());

        logoutCard.setBackground(createCardBg());

        // Rounded inputs

        firstNameInput.setBackground(createInputBg());

        lastNameInput.setBackground(createInputBg());

        phoneInput.setBackground(createInputBg());

        emailInput.setBackground(createInputBg());

        // Remove default tint

        pickPhotoButton.setBackgroundTintList(null);

        saveButton.setBackgroundTintList(null);

        logoutButton.setBackgroundTintList(null);

        // Button backgrounds

        pickPhotoButton.setBackground(
                createSoftButtonBg(COLOR_BADGE_BG)
        );

        saveButton.setBackground(
                createSoftButtonBg(COLOR_PRIMARY)
        );

        logoutButton.setBackground(
                createSoftButtonBg(COLOR_RED)
        );

        pickPhotoButton.setTextColor(COLOR_ACCENT);

        saveButton.setTextColor(Color.WHITE);

        logoutButton.setTextColor(Color.WHITE);
    }

    // ================= BUTTONS =================

    private void setupButtons() {

        pickPhotoButton.setOnClickListener(v ->
                pickImageLauncher.launch("image/*"));

        avatarImageView.setOnClickListener(v ->
                pickImageLauncher.launch("image/*"));

        avatarInitialView.setOnClickListener(v ->
                pickImageLauncher.launch("image/*"));

        saveButton.setOnClickListener(v ->
                saveProfileChanges());

        logoutButton.setOnClickListener(v ->
                confirmLogout());
    }

    // ================= LOAD USER DATA =================

    private void loadUserDataFromIntentAndPrefs() {

        SharedPreferences prefs =
                getSharedPreferences(
                        PREFS_NAME,
                        MODE_PRIVATE
                );

        Intent intent = getIntent();

        customerId = intent != null
                ? intent.getLongExtra("customerId", -1L)
                : -1L;

        if (customerId <= 0) return;

        String keyPrefix =
                "user_" + customerId + "_";

        String acc =
                getIntentString("accountNumber");

        if (acc.isEmpty()) {

            acc = getIntentString(
                    "senderAccountNumber"
            );
        }

        accountNumber = firstNonEmpty(
                acc,
                prefs.getString(
                        keyPrefix + "accountNumber",
                        ""
                )
        );

        firstName = firstNonEmpty(
                prefs.getString(
                        keyPrefix + "firstName",
                        ""
                ),
                getIntentString("firstName")
        );

        lastName = firstNonEmpty(
                prefs.getString(
                        keyPrefix + "lastName",
                        ""
                ),
                getIntentString("lastName")
        );

        phone = firstNonEmpty(
                prefs.getString(
                        keyPrefix + "phone",
                        ""
                ),
                getIntentString("phone")
        );

        email = firstNonEmpty(
                prefs.getString(
                        keyPrefix + "email",
                        ""
                ),
                getIntentString("email")
        );
    }

    // ================= INTENT STRING =================

    private String getIntentString(String key) {

        if (getIntent() == null) return "";

        String value =
                getIntent().getStringExtra(key);

        return value != null
                ? value.trim()
                : "";
    }

    // ================= SAVE LOCAL DATA =================

    private void saveUserDataToPrefs() {

        if (customerId <= 0) return;

        SharedPreferences prefs =
                getSharedPreferences(
                        PREFS_NAME,
                        MODE_PRIVATE
                );

        String keyPrefix =
                "user_" + customerId + "_";

        prefs.edit()

                .putString(
                        keyPrefix + "accountNumber",
                        accountNumber
                )

                .putString(
                        keyPrefix + "firstName",
                        firstName
                )

                .putString(
                        keyPrefix + "lastName",
                        lastName
                )

                .putString(
                        keyPrefix + "phone",
                        phone
                )

                .putString(
                        keyPrefix + "email",
                        email
                )

                .apply();
    }

    // ================= UPDATE FIELDS =================

    private void updateProfileFields() {

        firstNameInput.setText(firstName);

        lastNameInput.setText(lastName);

        phoneInput.setText(phone);

        emailInput.setText(email);

        updateHeaderTexts();
    }

    // ================= UPDATE HEADER =================

    private void updateHeaderTexts() {

        headerNameView.setText(
                getFullNameOrDefault()
        );

        headerEmailView.setText(

                email.isEmpty()

                        ? "Client #" + customerId

                        : email
        );

        if (avatarImageView.getVisibility()
                != View.VISIBLE) {

            avatarInitialView.setText(
                    getInitials()
            );
        }
    }

    // ================= FULL NAME =================

    private String getFullNameOrDefault() {

        String fullName =
                (firstName + " " + lastName).trim();

        return fullName.isEmpty()
                ? "Utilisateur D17"
                : fullName;
    }

    // ================= INITIALS =================

    private String getInitials() {

        StringBuilder initials =
                new StringBuilder();

        if (!firstName.isEmpty()) {

            initials.append(
                    firstName.substring(0, 1)
            );
        }

        if (!lastName.isEmpty()) {

            initials.append(
                    lastName.substring(0, 1)
            );
        }

        if (initials.length() == 0) {

            initials.append("U");
        }

        return initials.toString()
                .toUpperCase(Locale.ROOT);
    }

    // ================= SAVE PROFILE =================

    private void saveProfileChanges() {

        if (isSaving || isRefreshing) return;

        if (customerId <= 0) {

            showMessage("Client non identifié");

            return;
        }

        String newFirst = firstNameInput
                .getText()
                .toString()
                .trim();

        String newLast = lastNameInput
                .getText()
                .toString()
                .trim();

        String newPhone = phoneInput
                .getText()
                .toString()
                .trim()
                .replace(" ", "")
                .replace("-", "");

        if (newPhone.startsWith("+216")) {

            newPhone = newPhone.substring(4);
        }

        String newEmail = emailInput
                .getText()
                .toString()
                .trim();

        // First name

        if (newFirst.isEmpty()) {

            firstNameInput.setError(
                    "Le prénom est obligatoire"
            );

            firstNameInput.requestFocus();

            return;
        }

        // Last name

        if (newLast.isEmpty()) {

            lastNameInput.setError(
                    "Le nom est obligatoire"
            );

            lastNameInput.requestFocus();

            return;
        }

        // Phone number

        if (!newPhone.matches("[2459][0-9]{7}")) {

            phoneInput.setError(
                    "Numéro de téléphone invalide"
            );

            phoneInput.requestFocus();

            return;
        }

        // Email

        if (!android.util.Patterns.EMAIL_ADDRESS
                .matcher(newEmail)
                .matches()) {

            emailInput.setError(
                    "Adresse e-mail invalide"
            );

            emailInput.requestFocus();

            return;
        }

        // Check if data changed

        if (newFirst.equals(firstName)
                && newLast.equals(lastName)
                && newPhone.equals(phone)
                && newEmail.equals(email)) {

            showMessage("Aucune modification");

            return;
        }

        syncProfileToBackend(
                newFirst,
                newLast,
                newPhone,
                newEmail
        );
    }

    // ================= UPDATE BACKEND =================

    private void syncProfileToBackend(
            String newFirst,
            String newLast,
            String newPhone,
            String newEmail
    ) {

        if (executor.isShutdown()) return;

        isSaving = true;

        setFormEnabled(false);

        saveButton.setText("Enregistrement...");

        executor.execute(() -> {

            HttpURLConnection connection = null;

            try {

                URL url = new URL(
                        CUSTOMER_URL + customerId
                );

                connection = (HttpURLConnection)
                        url.openConnection();

                connection.setRequestMethod("PUT");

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

                JSONObject payload =
                        new JSONObject();

                payload.put("firstName", newFirst);

                payload.put("lastName", newLast);

                payload.put("phone", newPhone);

                payload.put("email", newEmail);

                try (OutputStream output =
                             connection.getOutputStream()) {

                    output.write(
                            payload.toString()
                                    .getBytes(
                                            StandardCharsets.UTF_8
                                    )
                    );
                }

                int responseCode =
                        connection.getResponseCode();

                if (responseCode >= 200
                        && responseCode < 300) {

                    runOnUiThread(() -> {

                        if (!isActivityAvailable()) return;

                        firstName = newFirst;

                        lastName = newLast;

                        phone = newPhone;

                        email = newEmail;

                        saveUserDataToPrefs();

                        updateProfileFields();

                        resetSaveButton();

                        showMessage(
                                "Profil mis à jour avec succès"
                        );
                    });

                } else {

                    String response =
                            readResponse(
                                    connection.getErrorStream()
                            );

                    String errorMessage =
                            "Échec de la mise à jour ("
                                    + responseCode + ")";

                    try {

                        JSONObject error =
                                new JSONObject(response);

                        errorMessage =
                                error.optString(
                                        "message",
                                        errorMessage
                                );

                    } catch (Exception ignored) {
                    }

                    showSaveError(errorMessage);
                }

            } catch (Exception e) {

                Log.e(
                        TAG,
                        "Erreur mise à jour profil",
                        e
                );

                showSaveError(
                        "Impossible de confirmer la mise à jour. "
                                + "Actualisez le profil."
                );

            } finally {

                if (connection != null) {

                    connection.disconnect();
                }
            }
        });
    }

    // ================= SAVE ERROR =================

    private void showSaveError(String message) {

        runOnUiThread(() -> {

            if (!isActivityAvailable()) return;

            resetSaveButton();

            Toast.makeText(
                    ProfileActivity.this,
                    message,
                    Toast.LENGTH_LONG
            ).show();
        });
    }

    // ================= RESET SAVE BUTTON =================

    private void resetSaveButton() {

        isSaving = false;

        setFormEnabled(true);

        saveButton.setText(
                "Enregistrer les modifications"
        );
    }

    // ================= ENABLE FORM =================

    private void setFormEnabled(boolean enabled) {

        firstNameInput.setEnabled(enabled);

        lastNameInput.setEnabled(enabled);

        phoneInput.setEnabled(enabled);

        emailInput.setEnabled(enabled);

        saveButton.setEnabled(enabled);
    }

    // ================= REFRESH PROFILE =================

    private void refreshProfileData() {

        if (isRefreshing
                || isSaving
                || executor.isShutdown()) {

            return;
        }

        if (customerId <= 0) {

            showMessage("Client non identifié");

            return;
        }

        isRefreshing = true;

        setFormEnabled(false);

        pullBannerView.setVisibility(
                View.VISIBLE
        );

        executor.execute(() -> {

            HttpURLConnection connection = null;

            try {

                URL url = new URL(
                        CUSTOMER_URL + customerId
                );

                connection = (HttpURLConnection)
                        url.openConnection();

                connection.setRequestMethod("GET");

                connection.setRequestProperty(
                        "Accept",
                        "application/json"
                );

                connection.setConnectTimeout(10000);

                connection.setReadTimeout(10000);

                int responseCode =
                        connection.getResponseCode();

                if (responseCode != 200) {

                    throw new Exception(
                            "HTTP " + responseCode
                    );
                }

                String response =
                        readResponse(
                                connection.getInputStream()
                        );

                JSONObject json =
                        new JSONObject(response);

                JSONObject data =
                        json.optJSONObject("customer");

                if (data == null) {

                    data = json.optJSONObject("data");
                }

                if (data == null) {

                    data = json;
                }

                final String remoteFirst =
                        data.optString(
                                "firstName",
                                data.optString(
                                        "first_name",
                                        firstName
                                )
                        ).trim();

                final String remoteLast =
                        data.optString(
                                "lastName",
                                data.optString(
                                        "last_name",
                                        lastName
                                )
                        ).trim();

                final String remotePhone =
                        data.optString(
                                "phone",
                                data.optString(
                                        "telephone",
                                        phone
                                )
                        ).trim();

                final String remoteEmail =
                        data.optString(
                                "email",
                                email
                        ).trim();

                runOnUiThread(() -> {

                    if (!isActivityAvailable()) return;

                    firstName = remoteFirst;

                    lastName = remoteLast;

                    phone = remotePhone;

                    email = remoteEmail;

                    saveUserDataToPrefs();

                    updateProfileFields();

                    bindSavedAvatarIfExists();

                    finishRefresh();

                    // Aucun Toast après actualisation.
                    // Le profil est actualisé silencieusement.
                });

            } catch (Exception e) {

                Log.e(
                        TAG,
                        "Erreur récupération profil",
                        e
                );

                runOnUiThread(() -> {

                    if (!isActivityAvailable()) return;

                    finishRefresh();

                    showMessage(
                            "Serveur indisponible. "
                                    + "Données locales affichées."
                    );
                });

            } finally {

                if (connection != null) {

                    connection.disconnect();
                }
            }
        });
    }

    // ================= FINISH REFRESH =================

    private void finishRefresh() {

        isRefreshing = false;

        setFormEnabled(true);

        pullBannerView.setVisibility(
                View.GONE
        );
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

    // ================= AVATAR FILE =================

    private File getAvatarFile() {

        return new File(
                getFilesDir(),
                "profile_avatar_" + customerId + ".jpg"
        );
    }

    // ================= SELECT IMAGE =================

    private void handleSelectedImageUri(Uri uri) {

        if (uri == null
                || customerId <= 0
                || executor.isShutdown()) {

            return;
        }

        executor.execute(() -> {

            Bitmap decoded = null;

            try {

                BitmapFactory.Options bounds =
                        new BitmapFactory.Options();

                bounds.inJustDecodeBounds = true;

                try (InputStream input =
                             getContentResolver()
                                     .openInputStream(uri)) {

                    if (input == null) {

                        throw new Exception(
                                "Image inaccessible"
                        );
                    }

                    BitmapFactory.decodeStream(
                            input,
                            null,
                            bounds
                    );
                }

                int sampleSize = 1;

                while (
                        bounds.outWidth / sampleSize > 1024
                                || bounds.outHeight / sampleSize > 1024
                ) {

                    sampleSize *= 2;
                }

                BitmapFactory.Options options =
                        new BitmapFactory.Options();

                options.inSampleSize = sampleSize;

                try (InputStream input =
                             getContentResolver()
                                     .openInputStream(uri)) {

                    if (input == null) {

                        throw new Exception(
                                "Image inaccessible"
                        );
                    }

                    decoded =
                            BitmapFactory.decodeStream(
                                    input,
                                    null,
                                    options
                            );
                }

                if (decoded == null) {

                    throw new Exception(
                            "Image invalide"
                    );
                }

                File avatarFile = getAvatarFile();

                try (FileOutputStream output =
                             new FileOutputStream(
                                     avatarFile
                             )) {

                    boolean saved = decoded.compress(
                            Bitmap.CompressFormat.JPEG,
                            88,
                            output
                    );

                    if (!saved) {

                        throw new Exception(
                                "Enregistrement impossible"
                        );
                    }
                }

                runOnUiThread(() -> {

                    if (!isActivityAvailable()) return;

                    bindSavedAvatarIfExists();

                    showMessage(
                            "Photo de profil mise à jour"
                    );
                });

            } catch (Exception e) {

                Log.e(
                        TAG,
                        "Erreur photo de profil",
                        e
                );

                runOnUiThread(() -> {

                    if (!isActivityAvailable()) return;

                    showMessage(
                            "Impossible de charger la photo"
                    );
                });

            } finally {

                if (decoded != null) {

                    decoded.recycle();
                }
            }
        });
    }

    // ================= LOAD SAVED AVATAR =================

    private void bindSavedAvatarIfExists() {

        File file = getAvatarFile();

        if (file.exists()) {

            Bitmap bitmap =
                    BitmapFactory.decodeFile(
                            file.getAbsolutePath()
                    );

            if (bitmap != null) {

                avatarImageView.setImageBitmap(bitmap);

                avatarImageView.setVisibility(
                        View.VISIBLE
                );

                avatarInitialView.setVisibility(
                        View.GONE
                );

                return;
            }
        }

        avatarImageView.setImageDrawable(null);

        avatarImageView.setVisibility(View.GONE);

        avatarInitialView.setVisibility(View.VISIBLE);

        avatarInitialView.setText(getInitials());
    }

    // ================= BOTTOM NAVBAR =================

    private void setupBottomNavbar() {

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
                navigateTo(HistoryActivity.class));

        // PROFILE

        profileTab.setOnClickListener(v ->
                refreshProfileData());
    }

    // ================= NAVIGATION =================

    private void navigateTo(Class<?> destination) {

        if (isSaving) {

            showMessage(
                    "Enregistrement en cours..."
            );

            return;
        }

        Intent intent = new Intent(
                ProfileActivity.this,
                destination
        );

        if (getIntent().getExtras() != null) {

            intent.putExtras(
                    getIntent().getExtras()
            );
        }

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
                "firstName",
                firstName
        );

        intent.putExtra(
                "lastName",
                lastName
        );

        intent.putExtra(
                "customerName",
                getFullNameOrDefault()
        );

        intent.putExtra(
                "phone",
                phone
        );

        intent.putExtra(
                "email",
                email
        );

        // Destination must fetch the current balance.

        intent.removeExtra("balance");

        startActivity(intent);

        finish();
    }

    // ================= PULL TO REFRESH =================

    private void setupPullToRefresh() {

        profileScrollView.setOnTouchListener(

                (view, event) -> {

                    switch (event.getActionMasked()) {

                        case MotionEvent.ACTION_DOWN:

                            touchStartY = event.getY();

                            break;

                        case MotionEvent.ACTION_MOVE:

                            float pullDistance =
                                    event.getY() - touchStartY;

                            if (
                                    profileScrollView.getScrollY() <= 0

                                            && pullDistance > dp(115)

                                            && !isRefreshing

                                            && !isSaving
                            ) {

                                touchStartY = event.getY();

                                refreshProfileData();
                            }

                            break;

                        case MotionEvent.ACTION_UP:

                            view.performClick();

                            break;

                        default:

                            break;
                    }

                    return false;
                }
        );
    }

    // ================= LOGOUT CONFIRMATION =================

    private void confirmLogout() {

        if (isSaving) {

            showMessage(
                    "Enregistrement en cours..."
            );

            return;
        }

        new AlertDialog.Builder(this)

                .setTitle("Déconnexion")

                .setMessage(
                        "Voulez-vous vraiment vous déconnecter ?"
                )

                .setNegativeButton(
                        "Annuler",
                        null
                )

                .setPositiveButton(
                        "Déconnexion",
                        (dialog, which) -> performLogout()
                )

                .show();
    }

    // ================= LOGOUT =================

    private void performLogout() {

        SharedPreferences prefs =
                getSharedPreferences(
                        PREFS_NAME,
                        MODE_PRIVATE
                );

        String keyPrefix =
                "user_" + customerId + "_";

        prefs.edit()

                .remove("customerId")

                .remove(keyPrefix + "accountNumber")

                .remove(keyPrefix + "firstName")

                .remove(keyPrefix + "lastName")

                .remove(keyPrefix + "phone")

                .remove(keyPrefix + "email")

                .apply();

        Intent intent = new Intent(
                ProfileActivity.this,
                MainActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    // ================= CARD BACKGROUND =================

    private GradientDrawable createCardBg() {

        GradientDrawable drawable =
                new GradientDrawable();

        drawable.setColor(Color.WHITE);

        drawable.setCornerRadius(dp(16));

        drawable.setStroke(
                dp(1),
                COLOR_BORDER
        );

        return drawable;
    }

    // ================= INPUT BACKGROUND =================

    private GradientDrawable createInputBg() {

        GradientDrawable drawable =
                new GradientDrawable();

        drawable.setColor(COLOR_BG);

        drawable.setCornerRadius(dp(10));

        drawable.setStroke(
                dp(1),
                COLOR_BORDER
        );

        return drawable;
    }

    // ================= BUTTON BACKGROUND =================

    private GradientDrawable createSoftButtonBg(
            int color
    ) {

        GradientDrawable drawable =
                new GradientDrawable();

        drawable.setColor(color);

        drawable.setCornerRadius(dp(10));

        return drawable;
    }

    // ================= FIRST NON EMPTY =================

    private String firstNonEmpty(
            String primary,
            String fallback
    ) {

        if (primary != null
                && !primary.trim().isEmpty()) {

            return primary.trim();
        }

        return fallback != null
                ? fallback.trim()
                : "";
    }

    // ================= TOAST =================

    private void showMessage(String message) {

        Toast.makeText(
                ProfileActivity.this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    // ================= ACTIVITY STATE =================

    private boolean isActivityAvailable() {

        return !isFinishing()
                && !isDestroyed();
    }

    // ================= DP =================

    private int dp(int value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics()
                        .density + 0.5f
        );
    }

    // ================= DESTROY =================

    @Override
    protected void onDestroy() {

        super.onDestroy();

        executor.shutdownNow();
    }
}
