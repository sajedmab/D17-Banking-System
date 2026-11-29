
const SERVICES = {
  customer:
    import.meta.env.VITE_CUSTOMER_API_URL ||
    "http://localhost:8081",

  account:
    import.meta.env.VITE_ACCOUNT_API_URL ||
    "http://localhost:8082",

  transaction:
    import.meta.env.VITE_TRANSACTION_API_URL ||
    "http://localhost:8083",

  notification:
    import.meta.env.VITE_NOTIFICATION_URL ||
    "http://localhost:8084",
};

// ==========================================
// SESSION MANAGEMENT
// ==========================================

export function getToken() {
  return localStorage.getItem("adminToken");
}

export function setSession({ token, admin }) {
  if (token) {
    localStorage.setItem("adminToken", token);
  }

  if (admin) {
    localStorage.setItem(
      "adminUser",
      JSON.stringify(admin)
    );
  }
}

export function clearSession() {
  localStorage.removeItem("adminToken");
  localStorage.removeItem("adminUser");
}

// ==========================================
// GENERIC API REQUEST
// ==========================================

export async function apiRequest(
  serviceKey,
  endpoint,
  options = {}
) {
  const baseUrl = SERVICES[serviceKey];

  if (!baseUrl) {
    throw new Error(
      `Service inconnu : ${serviceKey}`
    );
  }

  const token = getToken();

  const headers = {
    "Content-Type": "application/json",

    ...(token
      ? { Authorization: `Bearer ${token}` }
      : {}),

    ...(options.headers || {}),
  };

  let response;

  try {
    response = await fetch(
      `${baseUrl.replace(/\/+$/, "")}${endpoint}`,
      {
        ...options,
        headers,
      }
    );
  } catch (error) {
    if (error.name === "AbortError") {
      throw error;
    }

    throw new Error(
      `Impossible de contacter le service ${serviceKey}.`
    );
  }

  // Handle empty responses and JSON responses

  const raw = await response.text();

  let data = {};

  if (raw) {
    try {
      data = JSON.parse(raw);
    } catch {
      data = { message: raw };
    }
  }

  // Handle unauthorized requests

  if (
    response.status === 401 ||
    response.status === 403
  ) {
    clearSession();

    window.dispatchEvent(
      new Event("admin:unauthorized")
    );
  }

  // Handle server errors

  if (!response.ok) {
    throw new Error(
      data?.message ||
        data?.error ||
        `Erreur serveur (${response.status})`
    );
  }

  return data;
}

// ==========================================
// AUTHENTICATION API
// ==========================================

export const authApi = {
  login: (email, password) =>
    apiRequest(
      "customer",
      "/api/customers/login",
      {
        method: "POST",

        body: JSON.stringify({
          email,
          password,
        }),
      }
    ),
};

// ==========================================
// NOTIFICATION API
// ==========================================

export const notificationApi = {

  // Get all admin notifications

  getAll: () =>
    apiRequest(
      "notification",
      "/api/notifications/admin"
    ),

  // Get unread admin notifications

  getUnread: () =>
    apiRequest(
      "notification",
      "/api/notifications/admin/unread"
    ),

  // Get unread notification count

  getUnreadCount: async () => {
    const data = await apiRequest(
      "notification",
      "/api/notifications/admin/count"
    );

    return Number(data.count || 0);
  },

  // Filter notifications by category

  getByCategory: (category) => {
    if (
      !category ||
      category.toUpperCase() === "ALL"
    ) {
      return apiRequest(
        "notification",
        "/api/notifications/admin"
      );
    }

    return apiRequest(
      "notification",
      `/api/notifications/admin/category/${encodeURIComponent(
        category.toUpperCase()
      )}`
    );
  },

  // Mark one notification as read

  markAsRead: (notificationId) =>
    apiRequest(
      "notification",
      `/api/notifications/admin/${encodeURIComponent(
        notificationId
      )}/read`,
      {
        method: "PATCH",
      }
    ),

  // Mark all notifications as read

  markAllAsRead: () =>
    apiRequest(
      "notification",
      "/api/notifications/admin/read-all",
      {
        method: "PATCH",
      }
    ),
};

// ==========================================
// ADMIN API
// ==========================================

export const adminApi = {

  // ========================================
  // CUSTOMERS
  // ========================================

  getCustomers: () =>
    apiRequest(
      "customer",
      "/api/customers"
    ),

  // ========================================
  // ACCOUNTS
  // ========================================

  getCustomerAccounts: (customerId) =>
    apiRequest(
      "account",
      `/api/accounts/customer/${encodeURIComponent(
        customerId
      )}`
    ),

  updateAccountStatus: (
    accountNumber,
    status
  ) =>
    apiRequest(
      "account",
      `/api/accounts/${encodeURIComponent(
        accountNumber
      )}/status`,
      {
        method: "PATCH",

        body: JSON.stringify({
          status,
        }),
      }
    ),

  // ========================================
  // TRANSACTIONS
  // ========================================

  getTransactions: () =>
    apiRequest(
      "transaction",
      "/api/transactions"
    ),

  getTransactionsByAccount: (accountNumber) =>
    apiRequest(
      "transaction",
      `/api/transactions/account/${encodeURIComponent(
        accountNumber
      )}`
    ),

  // ========================================
  // NOTIFICATIONS
  // ========================================

  getNotifications: () =>
    notificationApi.getAll(),

  getUnreadNotifications: () =>
    notificationApi.getUnread(),

  getNotificationCount: () =>
    notificationApi.getUnreadCount(),

  getNotificationsByCategory: (category) =>
    notificationApi.getByCategory(category),

  markNotificationAsRead: (notificationId) =>
    notificationApi.markAsRead(notificationId),

  markAllNotificationsAsRead: () =>
    notificationApi.markAllAsRead(),
};
