package tn.demo.customer.controller;

import tn.demo.customer.client.AccountClient;
import tn.demo.customer.entity.Customer;
import tn.demo.customer.repository.CustomerRepository;
import tn.demo.customer.service.TransferPinService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/customers")
@CrossOrigin
public class CustomerController {

    private final CustomerRepository customerRepository;
    private final RestClient restClient;
    private final PasswordEncoder passwordEncoder;
    private final TransferPinService transferPinService;
    private final AccountClient accountClient;

    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.customer-service.base-url}")
    private String baseUrl;

    public CustomerController(
            CustomerRepository customerRepository,
            PasswordEncoder passwordEncoder,
            TransferPinService transferPinService,
            AccountClient accountClient) {

        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.transferPinService = transferPinService;
        this.accountClient = accountClient;
        this.restClient = RestClient.create();
    }

    // ==========================================
    // REGISTER CUSTOMER
    // ==========================================

    @PostMapping
    public ResponseEntity<?> createCustomer(
            @RequestBody RegistrationCustomerRequest request) {

        if (request.firstName() == null
                || request.firstName().isBlank()
                || request.lastName() == null
                || request.lastName().isBlank()
                || request.email() == null
                || request.email().isBlank()
                || request.password() == null
                || request.password().isBlank()
                || request.transferPin() == null
                || request.transferPin().isBlank()) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "message",
                            "Required customer information is missing"
                    ));
        }

        // Validate password
        if (request.password().length() < 6) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "message",
                            "Password must contain at least 6 characters"
                    ));
        }

        // Validate transfer PIN: exactly 4 digits
        if (!request.transferPin().matches("\\d{4}")) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "message",
                            "Transfer PIN must contain exactly 4 digits"
                    ));
        }

        // Validate phone number
        if (request.phone() != null
                && !request.phone().matches("[2459][0-9]{7}")) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "message",
                            "Invalid phone number"
                    ));
        }

        // Check existing email
        if (customerRepository
                .findByEmailIgnoreCase(request.email().trim())
                .isPresent()) {

            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of(
                            "message",
                            "Email already exists"
                    ));
        }

        Customer customer = new Customer();

        customer.setFirstName(request.firstName().trim());
        customer.setLastName(request.lastName().trim());
        customer.setEmail(request.email().trim().toLowerCase());
        customer.setPhone(request.phone());
        customer.setDemoCustomerCode(request.demoCustomerCode());

        // Hash password
        customer.setPasswordHash(
                passwordEncoder.encode(request.password())
        );

        // Generate approval token
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        // Store hashed approval token
        customer.setApprovalTokenHash(hashToken(token));

        customer.setTokenExpiresAt(
                Instant.now().plus(Duration.ofMinutes(30))
        );

        customer.setStatus("PENDING");

        Customer savedCustomer =
                customerRepository.save(customer);

        // Save encrypted transfer PIN
        transferPinService.setTransferPin(
                savedCustomer.getId(),
                request.transferPin()
        );

        // Publish notification to Backoffice
        publishCustomerEvent(
                savedCustomer,
                "CUSTOMER_CREATED",
                "Nouveau client",
                "Un nouveau client vient de s'inscrire."
        );

        String approveUrl = baseUrl
                + "/api/customers/decision/"
                + token + "?action=approve";

        String rejectUrl = baseUrl
                + "/api/customers/decision/"
                + token + "?action=reject";

        try {

            RegistrationRequest notificationRequest =
                    new RegistrationRequest(
                            savedCustomer.getFirstName(),
                            savedCustomer.getLastName(),
                            savedCustomer.getEmail(),
                            savedCustomer.getPhone(),
                            approveUrl,
                            rejectUrl
                    );

            restClient.post()
                    .uri(
                            "http://notification-service:8084"
                            + "/api/notifications/registration-request"
                    )
                    .body(notificationRequest)
                    .retrieve()
                    .toBodilessEntity();

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Map.of(
                            "message",
                            "Registration successful. Waiting for approval.",
                            "status",
                            savedCustomer.getStatus()
                    ));

        } catch (RestClientException e) {

            System.err.println(
                    "Registration notification failed: "
                            + e.getClass().getSimpleName()
            );

            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of(
                            "message",
                            "Customer saved, but notification email failed."
                    ));
        }
    }

    // ==========================================
    // LOGIN CUSTOMER
    // ==========================================

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody LoginRequest request) {

        if (request.email() == null
                || request.email().isBlank()
                || request.password() == null
                || request.password().isBlank()) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "message",
                            "Email and password are required"
                    ));
        }

        Customer customer = customerRepository
                .findByEmailIgnoreCase(request.email().trim())
                .orElse(null);

        if (customer == null
                || customer.getPasswordHash() == null
                || !passwordEncoder.matches(
                        request.password(),
                        customer.getPasswordHash())) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "message",
                            "Invalid email or password"
                    ));
        }

        String status = customer.getStatus();

        if ("PENDING".equals(status)) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of(
                            "accountStatus", "PENDING",
                            "message",
                            "Your account is waiting for activation"
                    ));
        }

        if ("REJECTED".equals(status)) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of(
                            "accountStatus", "REJECTED",
                            "message",
                            "Your account registration was rejected"
                    ));
        }

        if (!"ACTIVE".equals(status)) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of(
                            "accountStatus",
                            status == null ? "UNKNOWN" : status,
                            "message",
                            "Account is not active"
                    ));
        }

        return ResponseEntity.ok(Map.of(
                "message", "Login successful",
                "accountStatus", "ACTIVE",
                "customerId", customer.getId(),
                "firstName", customer.getFirstName(),
                "lastName", customer.getLastName(),
                "email", customer.getEmail()
        ));
    }

    // ==========================================
    // APPROVAL / REJECTION CONFIRMATION PAGE
    // ==========================================

    @GetMapping("/decision/{token}")
    public ResponseEntity<String> showDecisionPage(
            @PathVariable String token,
            @RequestParam String action) {

        if (!"approve".equals(action)
                && !"reject".equals(action)) {

            return htmlResponse("Action invalide.");
        }

        Customer customer = findValidCustomer(token);

        if (customer == null) {

            return htmlResponse(
                    "Lien invalide ou expiré."
            );
        }

        String title = "approve".equals(action)
                ? "Confirmer la validation"
                : "Confirmer le refus";

        String button = "approve".equals(action)
                ? "Confirmer la validation"
                : "Confirmer le refus";

        String color = "approve".equals(action)
                ? "#198754"
                : "#dc3545";

        String page = """
                <!DOCTYPE html>
                <html lang="fr">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport"
                          content="width=device-width, initial-scale=1">
                    <title>%s</title>
                </head>

                <body style="font-family:Arial;
                             text-align:center;
                             padding:50px;">

                    <h2>%s</h2>

                    <p>
                        Voulez-vous vraiment confirmer cette décision ?
                    </p>

                    <form method="POST"
                          action="/api/customers/decision/%s/confirm">

                        <input type="hidden"
                               name="action"
                               value="%s">

                        <button type="submit"
                                style="background:%s;
                                       color:white;
                                       border:0;
                                       padding:14px 24px;
                                       border-radius:6px;
                                       cursor:pointer;">
                            %s
                        </button>

                    </form>

                </body>
                </html>
                """.formatted(
                title,
                title,
                token,
                action,
                color,
                button
        );

        return ResponseEntity.ok()
                .contentType(
                        new MediaType(
                                "text",
                                "html",
                                StandardCharsets.UTF_8
                        )
                )
                .body(page);
    }

    // ==========================================
    // CONFIRM CUSTOMER DECISION
    // ==========================================

    @PostMapping("/decision/{token}/confirm")
    public ResponseEntity<String> confirmDecision(
            @PathVariable String token,
            @RequestParam String action) {

        if (!"approve".equals(action)
                && !"reject".equals(action)) {

            return htmlResponse("Action invalide.");
        }

        Customer customer = findValidCustomer(token);

        if (customer == null) {

            return htmlResponse(
                    "Lien invalide, expiré ou déjà utilisé."
            );
        }

        String newStatus = "approve".equals(action)
                ? "ACTIVE"
                : "REJECTED";

        customer.setStatus(newStatus);

        // Invalidate approval token
        customer.setApprovalTokenHash(null);
        customer.setTokenExpiresAt(null);

        Customer savedCustomer =
                customerRepository.save(customer);

        // Notify Backoffice
        if ("ACTIVE".equals(newStatus)) {

            publishCustomerEvent(
                    savedCustomer,
                    "CUSTOMER_APPROVED",
                    "Client approuvé",
                    "La demande d'inscription a été approuvée."
            );

        } else {

            publishCustomerEvent(
                    savedCustomer,
                    "CUSTOMER_REJECTED",
                    "Client rejeté",
                    "La demande d'inscription a été rejetée."
            );
        }

        // Automatically create bank account
        if ("ACTIVE".equals(newStatus)) {

            try {

                accountClient.createDefaultAccount(
                        savedCustomer.getId()
                );

            } catch (RestClientException e) {

                System.err.println(
                        "Auto account creation failed: "
                                + e.getClass().getSimpleName()
                );
            }
        }

        // Send decision email
        try {

            DecisionRequest request =
                    new DecisionRequest(
                            savedCustomer.getEmail(),
                            newStatus
                    );

            restClient.post()
                    .uri(
                            "http://notification-service:8084"
                            + "/api/notifications/customer-decision"
                    )
                    .body(request)
                    .retrieve()
                    .toBodilessEntity();

            return htmlResponse(
                    "approve".equals(action)
                            ? "La validation a été confirmée."
                            : "Le refus a été confirmé."
            );

        } catch (RestClientException e) {

            System.err.println(
                    "Decision notification failed: "
                            + e.getClass().getSimpleName()
            );

            return htmlResponse(
                    "Décision enregistrée, mais l'envoi "
                    + "de l'email au client a échoué."
            );
        }
    }

    // ==========================================
    // FIND CUSTOMER BY APPROVAL TOKEN
    // ==========================================

    private Customer findValidCustomer(String token) {

        String tokenHash = hashToken(token);

        Customer customer = customerRepository
                .findByApprovalTokenHash(tokenHash)
                .orElse(null);

        if (customer == null
                || !"PENDING".equals(customer.getStatus())
                || customer.getTokenExpiresAt() == null
                || customer.getTokenExpiresAt()
                        .isBefore(Instant.now())) {

            return null;
        }

        return customer;
    }

    // ==========================================
    // SHA-256 TOKEN HASH
    // ==========================================

    private String hashToken(String token) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (Exception e) {

            throw new IllegalStateException(
                    "Unable to hash token",
                    e
            );
        }
    }

    // ==========================================
    // HTML RESPONSE
    // ==========================================

    private ResponseEntity<String> htmlResponse(
            String message) {

        String page = """
                <!DOCTYPE html>
                <html lang="fr">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport"
                          content="width=device-width, initial-scale=1">
                </head>

                <body style="font-family:Arial;
                             text-align:center;
                             padding:50px;">

                    <h2>%s</h2>

                </body>
                </html>
                """.formatted(message);

        return ResponseEntity.ok()
                .contentType(
                        new MediaType(
                                "text",
                                "html",
                                StandardCharsets.UTF_8
                        )
                )
                .body(page);
    }

    // ==========================================
    // FIND ACTIVE CUSTOMER BY PHONE
    // ==========================================

    @GetMapping("/internal/phone/{phone}")
    public ResponseEntity<?> findCustomerByPhone(
            @PathVariable String phone) {

        if (phone == null
                || !phone.matches("[2459][0-9]{7}")) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "message",
                            "Invalid phone number"
                    ));
        }

        List<Customer> customers =
                customerRepository.findByPhoneAndStatus(
                        phone,
                        "ACTIVE"
                );

        if (customers.isEmpty()) {

            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of(
                            "message",
                            "Recipient not found"
                    ));
        }

        if (customers.size() > 1) {

            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of(
                            "message",
                            "Duplicate phone number"
                    ));
        }

        Customer customer = customers.get(0);

        return ResponseEntity.ok(Map.of(
                "customerId", customer.getId(),
                "firstName", customer.getFirstName(),
                "lastName", customer.getLastName(),
                "email", customer.getEmail()
        ));
    }

    // ==========================================
    // VERIFY TRANSFER PIN
    // ==========================================

    @PostMapping("/internal/verify-transfer-pin")
    public ResponseEntity<?> verifyTransferPin(
            @RequestBody VerifyTransferPinRequest request) {

        if (request.customerId() == null
                || request.pin() == null
                || !request.pin().matches("\\d{4}")) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "message",
                            "Invalid request"
                    ));
        }

        Customer customer = customerRepository
                .findById(request.customerId())
                .orElse(null);

        if (customer == null
                || !"ACTIVE".equals(customer.getStatus())) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "message",
                            "Customer not authorized"
                    ));
        }

        boolean valid =
                transferPinService.verifyTransferPin(
                        request.customerId(),
                        request.pin()
                );

        if (!valid) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "message",
                            "Invalid transfer PIN"
                    ));
        }

        return ResponseEntity.ok(
                Map.of("valid", true)
        );
    }

    // ==========================================
    // GET ALL CUSTOMERS
    // ==========================================

    @GetMapping
    public List<Customer> getAllCustomers() {

        return customerRepository.findAll();
    }

    // ==========================================
    // GET CUSTOMER BY ID
    // ==========================================

    @GetMapping("/{id}")
    public ResponseEntity<Customer> getCustomerById(
            @PathVariable Long id) {

        return customerRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // ==========================================
    // UPDATE CUSTOMER
    // ==========================================

    @PutMapping("/{id}")
    public ResponseEntity<?> updateCustomer(
            @PathVariable Long id,
            @RequestBody Customer customer) {

        Customer existingCustomer =
                customerRepository.findById(id)
                        .orElse(null);

        if (existingCustomer == null) {

            return ResponseEntity.notFound().build();
        }

        existingCustomer.setFirstName(
                customer.getFirstName()
        );

        existingCustomer.setLastName(
                customer.getLastName()
        );

        existingCustomer.setEmail(
                customer.getEmail()
        );

        existingCustomer.setPhone(
                customer.getPhone()
        );

        existingCustomer.setDemoCustomerCode(
                customer.getDemoCustomerCode()
        );

        if (customer.getStatus() != null
                && !customer.getStatus().isBlank()) {

            existingCustomer.setStatus(
                    customer.getStatus()
            );
        }

        Customer updatedCustomer =
                customerRepository.save(existingCustomer);

        // Notify Backoffice
        publishCustomerEvent(
                updatedCustomer,
                "CUSTOMER_UPDATED",
                "Client modifié",
                "Les informations du client ont été modifiées."
        );

        return ResponseEntity.ok(updatedCustomer);
    }

    // ==========================================
    // DELETE CUSTOMER
    // ==========================================

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCustomer(
            @PathVariable Long id) {

        Customer customer =
                customerRepository.findById(id)
                        .orElse(null);

        if (customer == null) {

            return ResponseEntity.notFound().build();
        }

        customerRepository.deleteById(id);

        // Notify Backoffice
        publishCustomerEvent(
                customer,
                "CUSTOMER_DELETED",
                "Client supprimé",
                "Le client a été supprimé."
        );

        return ResponseEntity.noContent().build();
    }

    // ==========================================
    // PUBLISH CUSTOMER EVENT
    // ==========================================

    private void publishCustomerEvent(
            Customer customer,
            String type,
            String title,
            String description) {

        if (customer == null
                || customer.getId() == null) {

            return;
        }

        String customerName =
                customer.getFirstName()
                        + " "
                        + customer.getLastName();

        String eventReference =
                "CUS-"
                        + customer.getId()
                        + "-"
                        + UUID.randomUUID();

        CustomerEventRequest event =
                new CustomerEventRequest(
                        customer.getId(),
                        null,
                        null,
                        eventReference,
                        type,
                        "CUSTOMER",
                        title,
                        "CUSTOMER_SERVICE",
                        "ADMIN",
                        description
                                + " Client : "
                                + customerName
                );

        try {

            restClient.post()
                    .uri(
                            "http://notification-service:8084"
                            + "/api/notifications/events"
                    )
                    .body(event)
                    .retrieve()
                    .toBodilessEntity();

            System.out.println(
                    "Customer event published: " + type
            );

        } catch (RestClientException e) {

            System.err.println(
                    "Customer event failed: "
                            + type
                            + " - "
                            + e.getClass().getSimpleName()
            );
        }
    }

    // ==========================================
    // DTO: CUSTOMER EVENT
    // ==========================================

    public record CustomerEventRequest(

            Long customerId,

            String accountNumber,

            String transactionReference,

            String eventReference,

            String type,

            String category,

            String title,

            String sourceService,

            String recipientRole,

            String message

    ) {}

    // ==========================================
    // DTO: CUSTOMER REGISTRATION
    // ==========================================

    public record RegistrationCustomerRequest(

            String firstName,

            String lastName,

            String email,

            String phone,

            String demoCustomerCode,

            String password,

            String transferPin

    ) {}

    // ==========================================
    // DTO: LOGIN
    // ==========================================

    public record LoginRequest(

            String email,

            String password

    ) {}

    // ==========================================
    // DTO: REGISTRATION EMAIL
    // ==========================================

    public record RegistrationRequest(

            String firstName,

            String lastName,

            String email,

            String phone,

            String approveUrl,

            String rejectUrl

    ) {}

    // ==========================================
    // DTO: DECISION EMAIL
    // ==========================================

    public record DecisionRequest(

            String email,

            String status

    ) {}

    // ==========================================
    // DTO: VERIFY TRANSFER PIN
    // ==========================================

    public record VerifyTransferPinRequest(

            Long customerId,

            String pin

    ) {}
}