package tn.demo.d17mobile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class ApiClient {

    // يعمل مباشرة مع أوامر: adb reverse tcp:8081..8084 tcp:8081..8084
    private static final String HOST = "localhost";

    public static final String CUSTOMER_URL =
            "http://" + HOST + ":8081/api/customers";

    public static final String ACCOUNT_URL =
            "http://" + HOST + ":8082/api/accounts";

    public static final String TRANSACTION_URL =
            "http://" + HOST + ":8083/api/transactions";

    public static final String NOTIFICATION_URL =
            "http://" + HOST + ":8084/api/notifications";

    public static class ApiResponse {
        public final int code;
        public final String body;

        public ApiResponse(int code, String body) {
            this.code = code;
            this.body = body;
        }
    }

    public static int createCustomer(String jsonData) throws IOException {
        return sendPostRequest(CUSTOMER_URL, jsonData);
    }

    public static int sendPostRequest(String targetUrl, String jsonData) throws IOException {
        return sendPostWithResponse(targetUrl, jsonData).code;
    }

    public static ApiResponse sendPostWithResponse(String targetUrl, String jsonData) throws IOException {
        URL url = new URL(targetUrl);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();

        try {
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            connection.setRequestProperty("Accept", "application/json");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(60000);
            connection.setDoOutput(true);

            try (OutputStream output = connection.getOutputStream()) {
                output.write(jsonData.getBytes(StandardCharsets.UTF_8));
            }

            int responseCode = connection.getResponseCode();

            InputStream stream = (responseCode >= 200 && responseCode < 300)
                    ? connection.getInputStream()
                    : connection.getErrorStream();

            StringBuilder response = new StringBuilder();
            if (stream != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                }
            }

            System.out.println("API [" + targetUrl + "] (" + responseCode + "): " + response);
            return new ApiResponse(responseCode, response.toString());

        } finally {
            connection.disconnect();
        }
    }

    public static String sendGetRequest(String targetUrl) throws IOException {
        URL url = new URL(targetUrl);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();

        try {
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Accept", "application/json");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(60000);

            int responseCode = connection.getResponseCode();
            InputStream stream = (responseCode >= 200 && responseCode < 300)
                    ? connection.getInputStream()
                    : connection.getErrorStream();

            if (stream == null) return "";

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                return response.toString();
            }

        } finally {
            connection.disconnect();
        }
    }
}