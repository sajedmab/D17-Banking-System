package tn.demo.d17mobile;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RegisterActivity extends AppCompatActivity {

    private EditText firstNameInput, lastNameInput;
    private EditText emailRegisterInput, demoIdInput;
    private EditText phoneInput, cardLastFourInput;
    private EditText demoPinInput, appPasswordInput;

    private Button createAccountButton;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        firstNameInput = findViewById(R.id.firstNameInput);
        lastNameInput = findViewById(R.id.lastNameInput);
        emailRegisterInput = findViewById(R.id.emailRegisterInput);
        demoIdInput = findViewById(R.id.demoIdInput);
        phoneInput = findViewById(R.id.phoneInput);
        cardLastFourInput = findViewById(R.id.cardLastFourInput);
        demoPinInput = findViewById(R.id.demoPinInput);
        appPasswordInput = findViewById(R.id.appPasswordInput);

        createAccountButton = findViewById(R.id.createAccountButton);

        createAccountButton.setOnClickListener(v -> validateForm());
    }

    private boolean isLettersOnly(String value) {
        return value.matches("[\\p{L} ]+");
    }

    private void validateForm() {

        String firstName = firstNameInput.getText().toString().trim();
        String lastName = lastNameInput.getText().toString().trim();
        String email = emailRegisterInput.getText().toString().trim();
        String phone = phoneInput.getText().toString().trim();
        String demoCode = demoIdInput.getText().toString().trim();

        String cardLastFour = cardLastFourInput.getText().toString().trim();
        String demoPin = demoPinInput.getText().toString().trim();
        String appPassword = appPasswordInput.getText().toString().trim();

        // Vérification prénom
        if (!isLettersOnly(firstName)) {
            firstNameInput.setError("Prénom invalide");
            return;
        }

        // Vérification nom
        if (!isLettersOnly(lastName)) {
            lastNameInput.setError("Nom invalide");
            return;
        }

        // Vérification email
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailRegisterInput.setError("Email invalide");
            return;
        }

        // Vérification téléphone
        if (!phone.matches("[2459][0-9]{7}")) {
            phoneInput.setError("Téléphone invalide");
            return;
        }

        // Vérification code de démonstration
        if (!demoCode.matches("[0-9]{8}") ||
                !(demoCode.startsWith("0") ||
                        demoCode.startsWith("1"))) {
            demoIdInput.setError("Code de démonstration invalide");
            return;
        }

        // Vérification chiffres fictifs
        if (!cardLastFour.matches("[0-9]{4}")) {
            cardLastFourInput.setError("4 chiffres fictifs requis");
            return;
        }

        // Vérification code fictif
        if (!demoPin.matches("[0-9]{4}")) {
            demoPinInput.setError("Code fictif invalide");
            return;
        }

        // Vérification mot de passe de démonstration
        if (!appPassword.matches("[0-9]{6}")) {
            appPasswordInput.setError("Mot de passe invalide");
            return;
        }

        sendCustomerToBackend(
                firstName,
                lastName,
                email,
                phone,
                appPassword,
                demoPin
        );
    }

    private void sendCustomerToBackend(
            String firstName,
            String lastName,
            String email,
            String phone,
            String password,
            String transferPin) {

        createAccountButton.setEnabled(false);
        createAccountButton.setText("Envoi en cours...");

        executor.execute(() -> {

            int responseCode = -1;

            try {
                JSONObject customer = new JSONObject();

                customer.put("firstName", firstName);
                customer.put("lastName", lastName);
                customer.put("email", email);
                customer.put("phone", phone);
                customer.put("password", password);
                customer.put("transferPin", transferPin);

                customer.put(
                        "demoCustomerCode",
                        "DEMO" + System.currentTimeMillis()
                );

                responseCode = ApiClient.createCustomer(
                        customer.toString()
                );

            } catch (Exception e) {
                e.printStackTrace();
            }

            final int result = responseCode;

            runOnUiThread(() -> {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                if (result == 200 || result == 201) {

                    Toast.makeText(
                            RegisterActivity.this,
                            "Client créé avec succès !",
                            Toast.LENGTH_SHORT
                    ).show();

                    Intent intent = new Intent(
                            RegisterActivity.this,
                            MainActivity.class
                    );

                    intent.addFlags(
                            Intent.FLAG_ACTIVITY_CLEAR_TOP |
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                    );

                    startActivity(intent);
                    finish();

                } else {

                    createAccountButton.setEnabled(true);
                    createAccountButton.setText("Envoyer la demande");

                    Toast.makeText(
                            RegisterActivity.this,
                            "Erreur de connexion ou de création. Code : "
                                    + result,
                            Toast.LENGTH_LONG
                    ).show();
                }
            });
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}