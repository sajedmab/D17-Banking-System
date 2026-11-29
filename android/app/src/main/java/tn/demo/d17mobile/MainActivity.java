package tn.demo.d17mobile;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private EditText emailInput;
    private EditText passwordInput;
    private Button loginButton;
    private Button registerButton;
    private TextView forgotPassword;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    // Uses ApiClient.CUSTOMER_URL ("http://localhost:8081/api/customers") via adb reverse
    private static final String LOGIN_URL =
            ApiClient.CUSTOMER_URL + "/login";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        loginButton = findViewById(R.id.loginButton);
        registerButton = findViewById(R.id.registerButton);
        forgotPassword = findViewById(R.id.forgotPassword);

        // Login button
        loginButton.setOnClickListener(v -> {

            String email = emailInput.getText()
                    .toString().trim();

            String password = passwordInput.getText()
                    .toString();

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                emailInput.setError("Email invalide");
                return;
            }

            if (password.isEmpty()) {
                passwordInput.setError(
                        "Entrez votre mot de passe"
                );
                return;
            }

            loginUser(email, password);
        });

        // Register button
        registerButton.setOnClickListener(v -> {

            Intent intent = new Intent(
                    MainActivity.this,
                    RegisterActivity.class
            );

            startActivity(intent);
        });

        // Forgot password
        forgotPassword.setOnClickListener(v -> {

            Toast.makeText(
                    MainActivity.this,
                    "Récupération du mot de passe à ajouter",
                    Toast.LENGTH_SHORT
            ).show();
        });
    }

    private void loginUser(String email, String password) {

        loginButton.setEnabled(false);
        loginButton.setText("Vérification...");

        executor.execute(() -> {

            HttpURLConnection connection = null;

            try {

                URL url = new URL(LOGIN_URL);

                connection = (HttpURLConnection)
                        url.openConnection();

                connection.setRequestMethod("POST");
                connection.setRequestProperty(
                        "Content-Type", "application/json"
                );
                connection.setRequestProperty(
                        "Accept", "application/json"
                );

                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);
                connection.setDoOutput(true);

                JSONObject request = new JSONObject();
                request.put("email", email);
                request.put("password", password);

                try (OutputStream output =
                             connection.getOutputStream()) {

                    output.write(request.toString().getBytes(
                            StandardCharsets.UTF_8
                    ));
                }

                int responseCode = connection.getResponseCode();

                InputStream input =
                        responseCode >= 200 && responseCode < 400
                                ? connection.getInputStream()
                                : connection.getErrorStream();

                StringBuilder response = new StringBuilder();

                if (input != null) {

                    try (BufferedReader reader =
                                 new BufferedReader(
                                         new InputStreamReader(
                                                 input,
                                                 StandardCharsets.UTF_8
                                         ))) {

                        String line;

                        while ((line = reader.readLine()) != null) {
                            response.append(line);
                        }
                    }
                }

                JSONObject result = response.length() > 0
                        ? new JSONObject(response.toString())
                        : new JSONObject();

                String status =
                        result.optString("accountStatus", "");

                runOnUiThread(() -> {

                    loginButton.setEnabled(true);
                    loginButton.setText("Se connecter");

                    // ACTIVE
                    if (responseCode == 200
                            && "ACTIVE".equals(status)) {

                        Intent intent = new Intent(
                                MainActivity.this,
                                DashboardActivity.class
                        );

                        intent.putExtra(
                                "customerId",
                                result.optLong("customerId")
                        );

                        intent.putExtra(
                                "firstName",
                                result.optString("firstName")
                        );

                        intent.putExtra(
                                "lastName",
                                result.optString("lastName")
                        );

                        intent.putExtra(
                                "email",
                                result.optString("email")
                        );

                        startActivity(intent);
                        finish();
                    }

                    // PENDING
                    else if ("PENDING".equals(status)) {

                        showMessage(
                                "Votre compte est en attente d'activation. Veuillez patienter."
                        );
                    }

                    // REJECTED
                    else if ("REJECTED".equals(status)) {

                        showMessage(
                                "Votre demande d'inscription a été refusée."
                        );
                    }

                    // INVALID EMAIL OR PASSWORD
                    else if (responseCode == 401 || responseCode == 400) {

                        String errMsg = result.optString(
                                "message",
                                "Email ou mot de passe incorrect."
                        );
                        showMessage(errMsg);
                    }

                    else {

                        showMessage(
                                "Erreur de connexion au serveur (" + responseCode + ")."
                        );
                    }
                });

            } catch (Exception e) {

                e.printStackTrace();

                runOnUiThread(() -> {

                    loginButton.setEnabled(true);
                    loginButton.setText("Se connecter");

                    showMessage(
                            "Impossible de contacter le serveur."
                    );
                });

            } finally {

                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private void showMessage(String message) {

        Toast.makeText(
                MainActivity.this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}