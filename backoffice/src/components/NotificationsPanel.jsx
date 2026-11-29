
import { useEffect, useMemo, useState } from "react";
import { notificationApi } from "../services/api";

// ==========================================
// NOTIFICATION CATEGORIES
// ==========================================

const CATEGORIES = [
  { value: "ALL", label: "Toutes" },
  { value: "CUSTOMER", label: "Clients" },
  { value: "ACCOUNT", label: "Comptes" },
  { value: "TRANSACTION", label: "Transactions" },
  { value: "SECURITY", label: "Sécurité" },
  { value: "GENERAL", label: "Autres" },
];

const CATEGORY_STYLES = {
  CUSTOMER: {
    label: "Client",
    icon: "👤",
    color: "#2563eb",
    background: "#eff6ff",
  },

  ACCOUNT: {
    label: "Compte",
    icon: "💳",
    color: "#7c3aed",
    background: "#f5f3ff",
  },

  TRANSACTION: {
    label: "Transaction",
    icon: "💸",
    color: "#059669",
    background: "#ecfdf5",
  },

  SECURITY: {
    label: "Sécurité",
    icon: "🔒",
    color: "#dc2626",
    background: "#fef2f2",
  },

  GENERAL: {
    label: "Général",
    icon: "🔔",
    color: "#475569",
    background: "#f1f5f9",
  },
};

// ==========================================
// NOTIFICATION TITLES
// ==========================================

const NOTIFICATION_TITLES = {
  CUSTOMER_CREATED: "Nouveau client",
  CUSTOMER_APPROVED: "Client approuvé",
  CUSTOMER_REJECTED: "Client rejeté",
  CUSTOMER_UPDATED: "Client modifié",
  CUSTOMER_DELETED: "Client supprimé",

  REGISTRATION_REQUEST: "Nouvelle inscription",
  CUSTOMER_DECISION: "Décision administrateur",

  ACCOUNT_CREATED: "Nouveau compte bancaire",
  ACCOUNT_ACTIVATED: "Compte activé",
  ACCOUNT_BLOCKED: "Compte bloqué",
  ACCOUNT_CLOSED: "Compte fermé",
  ACCOUNT_PENDING: "Compte en attente",

  TRANSFER_COMPLETED: "Virement effectué",
  TRANSFER_SENT: "Virement envoyé",
  TRANSFER_RECEIVED: "Virement reçu",
  VIREMENT: "Virement bancaire",

  DEPOT: "Nouveau dépôt",
  DEPOSIT: "Nouveau dépôt",
  RETRAIT: "Nouveau retrait",
  WITHDRAWAL: "Nouveau retrait",

  PASSWORD_CHANGED: "Mot de passe modifié",
  PIN_CHANGED: "Code PIN modifié",
  LOGIN_ALERT: "Alerte de connexion",
};

// ==========================================
// HELPER FUNCTIONS
// ==========================================

function getCategory(notif) {
  const category = String(
    notif?.category || ""
  ).toUpperCase();

  if (category && CATEGORY_STYLES[category]) {
    return category;
  }

  const type = String(
    notif?.type || ""
  ).toUpperCase();

  if (
    type.startsWith("CUSTOMER_") ||
    type === "REGISTRATION_REQUEST" ||
    type === "PROFILE_UPDATED"
  ) {
    return "CUSTOMER";
  }

  if (type.startsWith("ACCOUNT_")) {
    return "ACCOUNT";
  }

  if (
    type.startsWith("TRANSFER_") ||
    type.startsWith("TRANSACTION_") ||
    [
      "VIREMENT",
      "DEPOT",
      "DEPOSIT",
      "RETRAIT",
      "WITHDRAWAL",
    ].includes(type) ||
    notif?.transactionReference
  ) {
    return "TRANSACTION";
  }

  if (
    [
      "PASSWORD_CHANGED",
      "PIN_CHANGED",
      "LOGIN_ALERT",
    ].includes(type)
  ) {
    return "SECURITY";
  }

  return "GENERAL";
}

function getTitle(notif) {
  const type = String(
    notif?.type || ""
  ).toUpperCase();

  return (
    notif?.title ||
    NOTIFICATION_TITLES[type] ||
    "Notification D17"
  );
}

function isUnread(notif) {
  return (
    String(notif?.status || "").toUpperCase() !==
      "READ" &&
    notif?.read !== true &&
    notif?.isRead !== true
  );
}

function getReference(notif) {
  return (
    notif?.transactionReference ||
    notif?.eventReference ||
    notif?.reference ||
    "-"
  );
}

function formatDateTime(rawDate) {
  if (!rawDate) return "-";

  const date = new Date(rawDate);

  if (Number.isNaN(date.getTime())) {
    return String(rawDate);
  }

  return date.toLocaleString("fr-TN", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}

function getDateValue(notif) {
  const date = new Date(
    notif?.createdAt ||
      notif?.timestamp ||
      notif?.date ||
      0
  ).getTime();

  return Number.isFinite(date) ? date : 0;
}

// ==========================================
// SHARED STYLES
// ==========================================

const buttonStyle = {
  border: "none",
  borderRadius: "8px",
  padding: "8px 14px",
  fontWeight: 600,
  cursor: "pointer",
};

const closeButtonStyle = {
  background: "transparent",
  border: "none",
  fontSize: "18px",
  cursor: "pointer",
  color: "#475569",
};

const detailsStyle = {
  fontSize: "12px",
  color: "#1e293b",
  background: "#ffffff",
  border: "1px solid #e2e8f0",
  borderRadius: "8px",
  padding: "10px",
  lineHeight: "1.8",
};

// ==========================================
// NOTIFICATIONS PANEL
// ==========================================

export default function NotificationsPanel({
  notifications = [],
  setNotifications,
  showNotifs,
  setShowNotifs,
  unreadCount,
  onOpenNotifications,
  onNotificationsChanged,
  allTransactions = [],
  customers = [],
  customerAccountsMap = {},
  getSourceAccount,
  getDestinationAccount,
}) {
  const [selectedNotif, setSelectedNotif] =
    useState(null);

  const [category, setCategory] =
    useState("ALL");

  const [onlyUnread, setOnlyUnread] =
    useState(false);

  const [busy, setBusy] = useState(false);

  const [error, setError] = useState("");

  const [showJson, setShowJson] =
    useState(false);

  // ========================================
  // CUSTOMER HELPERS
  // ========================================

  // ========================================
  // TRANSACTION DETAILS CACHE
  // ========================================

  const [transactionCache, setTransactionCache] =
    useState({});

  const transactionBaseUrl = (
    import.meta.env.VITE_TRANSACTION_API_URL ||
    "http://localhost:8083"
  ).replace(/\/+$/, "");

  const transactionReferences = useMemo(() => {
    const list = Array.isArray(notifications)
      ? notifications
      : [];

    return [...new Set(
      list
        .filter(
          (notif) =>
            getCategory(notif) === "TRANSACTION"
        )
        .map(
          (notif) =>
            String(
              notif.transactionReference ||
              notif.eventReference ||
              notif.reference ||
              ""
            ).trim()
        )
        .filter(Boolean)
    )];
  }, [notifications]);

  useEffect(() => {
    if (!showNotifs && !selectedNotif) return;

    const controller = new AbortController();

    const missingReferences =
      transactionReferences.filter(
        (reference) => !transactionCache[reference]
      );

    if (!missingReferences.length) return;

    const loadTransactionDetails = async () => {
      const results = await Promise.allSettled(
        missingReferences.map(async (reference) => {
          const token =
            localStorage.getItem("adminToken");

          const response = await fetch(
            `${transactionBaseUrl}/api/transactions/${encodeURIComponent(reference)}`,
            {
              method: "GET",
              signal: controller.signal,
              headers: {
                Accept: "application/json",
                ...(token
                  ? { Authorization: `Bearer ${token}` }
                  : {}),
              },
            }
          );

          if (!response.ok) {
            throw new Error(
              `Transaction introuvable : ${reference}`
            );
          }

          const data = await response.json();

          const transaction =
            data.transaction || data.data || data;

          return [reference, transaction];
        })
      );

      if (controller.signal.aborted) return;

      const loaded = {};

      results.forEach((result) => {
        if (result.status === "fulfilled") {
          const [reference, transaction] =
            result.value;

          loaded[reference] = transaction;
        }
      });

      if (Object.keys(loaded).length > 0) {
        setTransactionCache((previous) => ({
          ...previous,
          ...loaded,
        }));
      }
    };

    loadTransactionDetails();

    return () => controller.abort();

  }, [
    showNotifs,
    selectedNotif,
    transactionReferences,
    transactionBaseUrl,
    transactionCache,
  ]);

  const getCustomerById = (customerId) => {
    if (customerId == null) return null;

    return (
      customers.find(
        (customer) =>
          String(customer.id) ===
          String(customerId)
      ) || null
    );
  };

  const getCustomerByAccountNumber = (
    accountNumber
  ) => {
    if (!accountNumber || accountNumber === "-") {
      return null;
    }

    const target = String(accountNumber).trim();

    for (const [customerId, accounts] of
      Object.entries(customerAccountsMap || {})) {

      const list = Array.isArray(accounts)
        ? accounts
        : [];

      const account = list.find(
        (item) =>
          String(item.accountNumber || "").trim() ===
          target
      );

      if (account) {
        return getCustomerById(
          account.customerId ?? customerId
        );
      }
    }

    return null;
  };

  const formatFullName = (customer) => {
    if (!customer) return "";

    return [
      customer.firstName,
      customer.lastName,
    ]
      .filter(Boolean)
      .join(" ")
      .trim();
  };

  const formatAccountWithOwner = (
    accountNumber,
    fallbackCustomer = null
  ) => {
    const number = String(
      accountNumber || ""
    ).trim();

    const customer =
      fallbackCustomer ||
      getCustomerByAccountNumber(number);

    const name = formatFullName(customer);

    if (number && number !== "-") {
      return name
        ? `${name} (${number})`
        : number;
    }

    return name || "-";
  };

  // ========================================
  // NOTIFICATION METADATA
  // ========================================

  const getNotificationMeta = (notif) => {
    const notifCategory = getCategory(notif);

    const customer =
      getCustomerById(notif.customerId) ||
      getCustomerByAccountNumber(
        notif.accountNumber
      );

    const customerName =
      formatFullName(customer) ||
      (
        notif.customerId != null
          ? `Client #${notif.customerId}`
          : "-"
      );

    const reference = String(
      notif.transactionReference ||
      notif.eventReference ||
      notif.reference ||
      ""
    ).trim();

    // Find the real transaction
    const transactions = Array.isArray(allTransactions)
      ? allTransactions
      : [];

    const matchedTx =
      notifCategory === "TRANSACTION"
        ? (
            transactionCache[reference] ||
            transactions.find(
              (transaction) =>
                String(
                  transaction.transactionReference ||
                  transaction.reference ||
                  ""
                ).trim() === reference
            ) ||
            null
          )
        : null;

    // Source account
    const senderAccount =
      matchedTx?.accountNumber ||
      matchedTx?.senderAccountNumber ||
      matchedTx?.sourceAccountNumber ||
      notif.senderAccountNumber ||
      notif.senderAccount ||
      notif.sourceAccount ||
      (
        matchedTx && getSourceAccount
          ? getSourceAccount(matchedTx)
          : null
      ) ||
      (
        notif.type !== "TRANSFER_RECEIVED"
          ? notif.accountNumber
          : null
      ) ||
      "-";

    // Destination account
    const receiverAccount =
      matchedTx?.recipientAccountNumber ||
      matchedTx?.destinationAccountNumber ||
      matchedTx?.receiverAccountNumber ||
      notif.recipientAccountNumber ||
      notif.receiverAccount ||
      notif.destinationAccount ||
      (
        matchedTx && getDestinationAccount
          ? getDestinationAccount(matchedTx)
          : null
      ) ||
      (
        notif.type === "TRANSFER_RECEIVED"
          ? notif.accountNumber
          : null
      ) ||
      "-";

    const senderCustomer =
      getCustomerByAccountNumber(senderAccount) ||
      getCustomerById(
        matchedTx?.senderCustomerId ??
        notif.senderCustomerId
      );

    const receiverCustomer =
      getCustomerByAccountNumber(receiverAccount) ||
      getCustomerById(
        matchedTx?.recipientCustomerId ??
        matchedTx?.receiverCustomerId ??
        notif.receiverCustomerId
      );

    // Real transaction amount has priority
    const rawAmount =
      matchedTx?.amount ?? notif.amount;

    const currency =
      matchedTx?.currency ||
      notif.currency ||
      "TND";

    const validAmount =
      rawAmount != null &&
      String(rawAmount).trim() !== "" &&
      Number.isFinite(Number(rawAmount));

    const amount = validAmount
      ? `${Number(rawAmount).toFixed(2)} ${currency}`
      : "Indisponible";

    const date = formatDateTime(
      matchedTx?.createdAt ||
      notif.createdAt ||
      notif.timestamp ||
      notif.date
    );

    return {
      category: notifCategory,

      customerName,

      customerId:
        notif.customerId ?? "-",

      accountNumber:
        notif.accountNumber || "-",

      email:
        customer?.email || "-",

      phone:
        customer?.phone || "-",

      customerStatus:
        customer?.status || "-",

      sender: formatAccountWithOwner(
        senderAccount,
        senderCustomer
      ),

      receiver: formatAccountWithOwner(
        receiverAccount,
        receiverCustomer
      ),

      amount,

      date,

      reference: getReference(notif),

      sourceService:
        notif.sourceService || "-",
    };
  };

  const uniqueNotifications = useMemo(() => {
    const list = Array.isArray(notifications)
      ? notifications
      : [];

    const sorted = [...list].sort(
      (a, b) => getDateValue(b) - getDateValue(a)
    );

    const groups = new Map();

    sorted.forEach((notif, index) => {
      const notifCategory = getCategory(notif);

      const transactionRef = String(
        notif.transactionReference ||
          notif.reference ||
          ""
      ).trim();

      const eventRef = String(
        notif.eventReference || ""
      ).trim();

      let key;

      if (
        notifCategory === "TRANSACTION" &&
        transactionRef
      ) {
        key = `transaction:${transactionRef}`;
      } else if (eventRef) {
        key = `event:${eventRef}:${notif.type}`;
      } else if (notif.id != null) {
        key = `id:${notif.id}`;
      } else {
        key = `index:${index}`;
      }

      if (!groups.has(key)) {
        groups.set(key, []);
      }

      groups.get(key).push(notif);
    });

    return Array.from(
      groups.entries()
    ).map(([key, items]) => {
      const representative =
        items.find(
          (item) => item.recipientRole === "ADMIN"
        ) || items[0];

      const unread = items.some(isUnread);

      return {
        ...representative,
        _groupKey: key,
        _items: items,
        status: unread ? "UNREAD" : "READ",
        read: !unread,
        isRead: !unread,
      };
    });
  }, [notifications]);

  // ========================================
  // FILTER NOTIFICATIONS
  // ========================================

  const filteredNotifications = useMemo(() => {
    return uniqueNotifications.filter((notif) => {
      if (
        category !== "ALL" &&
        getCategory(notif) !== category
      ) {
        return false;
      }

      if (onlyUnread && !isUnread(notif)) {
        return false;
      }

      return true;
    });
  }, [
    uniqueNotifications,
    category,
    onlyUnread,
  ]);

  const groupedUnreadCount =
    uniqueNotifications.filter(isUnread).length;

  const displayUnreadCount =
    Array.isArray(notifications)
      ? groupedUnreadCount
      : unreadCount ?? 0;

  // ========================================
  // REFRESH FROM BACKEND
  // ========================================

  const refreshNotifications = async () => {
    if (onNotificationsChanged) {
      await onNotificationsChanged();
      return;
    }

    const data = await notificationApi.getAll();

    setNotifications?.(
      Array.isArray(data) ? data : []
    );
  };

  // ========================================
  // MARK ONE NOTIFICATION AS READ
  // ========================================

  const markAsRead = async (notif) => {
    if (!notif || busy) return;

    setBusy(true);
    setError("");

    const items = notif._items || [notif];

    const ids = [
      ...new Set(
        items
          .filter(
            (item) =>
              item.id != null && isUnread(item)
          )
          .map((item) => item.id)
      ),
    ];

    try {
      for (const id of ids) {
        await notificationApi.markAsRead(id);
      }

      setNotifications?.((previous) =>
        previous.map((item) =>
          ids.some(
            (id) =>
              String(id) === String(item.id)
          )
            ? {
                ...item,
                status: "READ",
                read: true,
                isRead: true,
              }
            : item
        )
      );

      setSelectedNotif((previous) =>
        previous?._groupKey === notif._groupKey
          ? {
              ...previous,
              status: "READ",
              read: true,
              isRead: true,
            }
          : previous
      );

      await refreshNotifications();

    } catch (err) {
      setError(
        err?.message ||
          "Impossible de marquer la notification comme lue."
      );

      // Recover server state if some requests succeeded

      try {
        await refreshNotifications();
      } catch {
        // Keep the original error visible
      }
    } finally {
      setBusy(false);
    }
  };

  // ========================================
  // MARK ALL NOTIFICATIONS AS READ
  // ========================================

  const markAllAsRead = async () => {
    if (busy) return;

    setBusy(true);
    setError("");

    try {
      await notificationApi.markAllAsRead();

      setNotifications?.((previous) =>
        previous.map((item) => ({
          ...item,
          status: "READ",
          read: true,
          isRead: true,
        }))
      );

      setSelectedNotif((previous) =>
        previous
          ? {
              ...previous,
              status: "READ",
              read: true,
              isRead: true,
            }
          : previous
      );

      await refreshNotifications();

    } catch (err) {
      setError(
        err?.message ||
          "Impossible de marquer les notifications comme lues."
      );
    } finally {
      setBusy(false);
    }
  };

  // ========================================
  // OPEN NOTIFICATION DETAILS
  // ========================================

  const handleOpenNotifModal = async (notif) => {
    setError("");
    setShowJson(false);
    setSelectedNotif(notif);

    if (isUnread(notif)) {
      await markAsRead(notif);
    }
  };

  // ========================================
  // CATEGORY-SPECIFIC DETAILS
  // ========================================

  const renderDetails = (
    notif,
    fullDetails = false
  ) => {
    const meta = getNotificationMeta(notif);

    const type = String(
      notif.type || ""
    ).toUpperCase();

    const isTransfer =
      type.startsWith("TRANSFER_") ||
      type === "VIREMENT" ||
      meta.receiver !== "-";

    return (
      <div style={detailsStyle}>

        {/* CUSTOMER DETAILS */}

        {meta.category === "CUSTOMER" && (
          <>
            <div>
              <strong>Client :</strong>{" "}
              {meta.customerName}
            </div>

            <div>
              <strong>ID client :</strong>{" "}
              {meta.customerId}
            </div>

            {fullDetails && (
              <>
                <div>
                  <strong>Email actuel :</strong>{" "}
                  {meta.email}
                </div>

                <div>
                  <strong>Téléphone actuel :</strong>{" "}
                  {meta.phone}
                </div>

                <div>
                  <strong>Statut actuel :</strong>{" "}
                  {meta.customerStatus}
                </div>
              </>
            )}
          </>
        )}

        {/* ACCOUNT DETAILS */}

        {meta.category === "ACCOUNT" && (
          <>
            <div>
              <strong>Compte bancaire :</strong>{" "}
              {meta.accountNumber}
            </div>

            <div>
              <strong>Client :</strong>{" "}
              {meta.customerName}
            </div>

            <div>
              <strong>ID client :</strong>{" "}
              {meta.customerId}
            </div>
          </>
        )}

        {/* TRANSACTION DETAILS */}

        {meta.category === "TRANSACTION" && (
          <>
            {isTransfer ? (
              <>
                <div>
                  <strong>Compte émetteur :</strong>{" "}
                  {meta.sender}
                </div>

                <div>
                  <strong>Compte destinataire :</strong>{" "}
                  {meta.receiver}
                </div>
              </>
            ) : (
              <div>
                <strong>Compte bancaire :</strong>{" "}
                {formatAccountWithOwner(
                  notif.accountNumber ||
                    meta.sender
                )}
              </div>
            )}

            <div>
              <strong>Montant :</strong>{" "}

              <span
                style={{
                  color: "#0284c7",
                  fontWeight: 700,
                }}
              >
                {meta.amount}
              </span>
            </div>
          </>
        )}

        {/* SECURITY DETAILS */}

        {meta.category === "SECURITY" && (
          <div>
            <strong>Client :</strong>{" "}
            {meta.customerName}
          </div>
        )}

        {/* COMMON DETAILS */}

        <div>
          <strong>Date :</strong> {meta.date}
        </div>

        {fullDetails && (
          <>
            <div>
              <strong>Référence :</strong>{" "}
              {meta.reference}
            </div>

            <div>
              <strong>Type :</strong>{" "}
              {notif.type || "-"}
            </div>

            <div>
              <strong>Service :</strong>{" "}
              {meta.sourceService}
            </div>

            <div>
              <strong>Statut :</strong>{" "}
              {isUnread(notif)
                ? "Non lue"
                : "Lue"}
            </div>
          </>
        )}
      </div>
    );
  };

  // ========================================
  // RENDER
  // ========================================

  return (
    <>
      {/* NOTIFICATIONS BUTTON */}

      <button
        type="button"
        onClick={onOpenNotifications}
        style={{
          ...buttonStyle,
          background: "#0284c7",
          color: "#ffffff",
          display: "flex",
          alignItems: "center",
          gap: "8px",
        }}
      >
        Notifications

        <span
          style={{
            background: "#ffffff",
            color: "#0284c7",
            borderRadius: "20px",
            padding: "2px 7px",
            fontSize: "11px",
            fontWeight: 700,
          }}
        >
          {displayUnreadCount}
        </span>
      </button>

      {/* NOTIFICATIONS POPUP */}

      {showNotifs && (
        <div
          style={{
            position: "absolute",
            right: 0,
            top: "44px",
            width: "460px",
            maxWidth: "calc(100vw - 24px)",
            maxHeight: "560px",
            overflowY: "auto",
            background: "#ffffff",
            border: "1px solid #e2e8f0",
            borderRadius: "12px",
            boxShadow:
              "0 12px 28px rgba(15,23,42,0.16)",
            padding: "14px",
            zIndex: 60,
          }}
        >
          {/* HEADER */}

          <div
            style={{
              display: "flex",
              justifyContent: "space-between",
              alignItems: "center",
              marginBottom: "12px",
            }}
          >
            <div>
              <strong
                style={{
                  fontSize: "16px",
                  color: "#0f172a",
                }}
              >
                Notifications
              </strong>

              <div
                style={{
                  color: "#64748b",
                  fontSize: "12px",
                  marginTop: "4px",
                }}
              >
                {uniqueNotifications.length} au total
                {" · "}
                {groupedUnreadCount} non lues
              </div>
            </div>

            <button
              type="button"
              aria-label="Fermer les notifications"
              onClick={() => setShowNotifs(false)}
              style={closeButtonStyle}
            >
              ✕
            </button>
          </div>

          {/* ACTIONS */}

          <div
            style={{
              display: "flex",
              justifyContent: "space-between",
              alignItems: "center",
              gap: "8px",
              marginBottom: "12px",
            }}
          >
            <label
              style={{
                display: "flex",
                alignItems: "center",
                gap: "6px",
                fontSize: "12px",
                color: "#475569",
                cursor: "pointer",
              }}
            >
              <input
                type="checkbox"
                checked={onlyUnread}
                onChange={(event) =>
                  setOnlyUnread(event.target.checked)
                }
              />

              Non lues uniquement
            </label>

            <button
              type="button"
              disabled={
                busy || groupedUnreadCount === 0
              }
              onClick={markAllAsRead}
              style={{
                ...buttonStyle,
                padding: "6px 9px",
                background: "#eff6ff",
                color: "#2563eb",
                fontSize: "11px",
                opacity:
                  busy || groupedUnreadCount === 0
                    ? 0.5
                    : 1,
              }}
            >
              Tout marquer comme lu
            </button>
          </div>

          {/* CATEGORY FILTERS */}

          <div
            style={{
              display: "flex",
              flexWrap: "wrap",
              gap: "6px",
              paddingBottom: "12px",
              borderBottom: "1px solid #e2e8f0",
              marginBottom: "12px",
            }}
          >
            {CATEGORIES.map((item) => {
              const active =
                category === item.value;

              return (
                <button
                  type="button"
                  key={item.value}
                  onClick={() =>
                    setCategory(item.value)
                  }
                  style={{
                    ...buttonStyle,
                    padding: "6px 10px",
                    fontSize: "11px",
                    background: active
                      ? "#0284c7"
                      : "#f1f5f9",
                    color: active
                      ? "#ffffff"
                      : "#475569",
                  }}
                >
                  {item.label}
                </button>
              );
            })}
          </div>

          {/* ERROR MESSAGE */}

          {error && (
            <div
              role="alert"
              style={{
                background: "#fef2f2",
                color: "#dc2626",
                padding: "10px",
                borderRadius: "8px",
                fontSize: "12px",
                marginBottom: "10px",
              }}
            >
              {error}
            </div>
          )}

          {/* EMPTY STATE */}

          {filteredNotifications.length === 0 && (
            <div
              style={{
                textAlign: "center",
                padding: "30px 12px",
                color: "#64748b",
              }}
            >
              <div
                style={{
                  fontSize: "30px",
                  marginBottom: "10px",
                }}
              >
                🔔
              </div>

              Aucune notification disponible.
            </div>
          )}

          {/* NOTIFICATION LIST */}

          {filteredNotifications.map((notif) => {
            const notifCategory =
              getCategory(notif);

            const style =
              CATEGORY_STYLES[notifCategory];

            const unread = isUnread(notif);

            return (
              <div
                key={notif._groupKey}
                role="button"
                tabIndex={0}
                onClick={() =>
                  handleOpenNotifModal(notif)
                }
                onKeyDown={(event) => {
                  if (
                    event.key === "Enter" ||
                    event.key === " "
                  ) {
                    event.preventDefault();
                    handleOpenNotifModal(notif);
                  }
                }}
                style={{
                  padding: "12px",
                  borderRadius: "10px",
                  marginBottom: "9px",
                  cursor: "pointer",
                  background: unread
                    ? "#f0f9ff"
                    : "#f8fafc",
                  border: unread
                    ? "1px solid #bae6fd"
                    : "1px solid #e2e8f0",
                }}
              >
                {/* CARD HEADER */}

                <div
                  style={{
                    display: "flex",
                    alignItems: "center",
                    gap: "10px",
                    marginBottom: "9px",
                  }}
                >
                  <div
                    style={{
                      width: "36px",
                      height: "36px",
                      flexShrink: 0,
                      borderRadius: "10px",
                      background: style.background,
                      display: "flex",
                      alignItems: "center",
                      justifyContent: "center",
                      fontSize: "18px",
                    }}
                  >
                    {style.icon}
                  </div>

                  <div style={{ flex: 1 }}>
                    <div
                      style={{
                        fontSize: "13px",
                        fontWeight: 700,
                        color: "#0f172a",
                      }}
                    >
                      {getTitle(notif)}
                    </div>

                    <div
                      style={{
                        fontSize: "11px",
                        color: style.color,
                        marginTop: "3px",
                      }}
                    >
                      {style.label}
                    </div>
                  </div>

                  {unread ? (
                    <span
                      title="Non lue"
                      style={{
                        width: "9px",
                        height: "9px",
                        borderRadius: "50%",
                        background: "#0284c7",
                        flexShrink: 0,
                      }}
                    />
                  ) : (
                    <span
                      style={{
                        color: "#64748b",
                        fontSize: "10px",
                      }}
                    >
                      Lue
                    </span>
                  )}
                </div>

                {/* MESSAGE */}

                {notif.message && (
                  <div
                    style={{
                      fontSize: "12px",
                      color: "#334155",
                      marginBottom: "9px",
                      lineHeight: "1.6",
                    }}
                  >
                    {notif.message}
                  </div>
                )}

                {/* DETAILS */}

                {renderDetails(notif)}
              </div>
            );
          })}
        </div>
      )}

      {/* NOTIFICATION DETAILS MODAL */}

      {selectedNotif && (
        <div
          onClick={() => setSelectedNotif(null)}
          style={{
            position: "fixed",
            inset: 0,
            background: "rgba(15,23,42,0.55)",
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            padding: "16px",
            zIndex: 120,
          }}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-label="Détails de la notification"
            onClick={(event) =>
              event.stopPropagation()
            }
            style={{
              background: "#ffffff",
              borderRadius: "14px",
              padding: "22px",
              width: "100%",
              maxWidth: "540px",
              maxHeight: "88vh",
              overflowY: "auto",
              boxShadow:
                "0 20px 45px rgba(0,0,0,0.25)",
            }}
          >
            {/* MODAL HEADER */}

            <div
              style={{
                display: "flex",
                justifyContent: "space-between",
                alignItems: "center",
                marginBottom: "16px",
              }}
            >
              <div>
                <h3
                  style={{
                    margin: 0,
                    color: "#0f172a",
                    fontSize: "18px",
                  }}
                >
                  {getTitle(selectedNotif)}
                </h3>

                <div
                  style={{
                    fontSize: "12px",
                    color: isUnread(selectedNotif)
                      ? "#0284c7"
                      : "#16a34a",
                    marginTop: "5px",
                  }}
                >
                  {isUnread(selectedNotif)
                    ? "Non lue"
                    : "Lue"}
                </div>
              </div>

              <button
                type="button"
                aria-label="Fermer"
                onClick={() =>
                  setSelectedNotif(null)
                }
                style={closeButtonStyle}
              >
                ✕
              </button>
            </div>

            {/* MESSAGE */}

            <div
              style={{
                background: "#f8fafc",
                borderRadius: "8px",
                padding: "12px",
                marginBottom: "14px",
                fontSize: "13px",
                color: "#334155",
                lineHeight: "1.6",
              }}
            >
              {selectedNotif.message ||
                "Aucun message disponible."}
            </div>

            {/* FULL DETAILS */}

            {renderDetails(selectedNotif, true)}

            {/* JSON DETAILS */}

            <button
              type="button"
              onClick={() =>
                setShowJson((previous) => !previous)
              }
              style={{
                ...buttonStyle,
                background: "#f1f5f9",
                color: "#475569",
                fontSize: "12px",
                marginTop: "14px",
                marginBottom: "10px",
              }}
            >
              {showJson
                ? "Masquer les données JSON"
                : "Afficher les données JSON"}
            </button>

            {showJson && (
              <pre
                style={{
                  margin: "0 0 14px",
                  padding: "12px",
                  background: "#0f172a",
                  color: "#e2e8f0",
                  borderRadius: "8px",
                  fontSize: "11px",
                  overflowX: "auto",
                }}
              >
                {JSON.stringify(
                  selectedNotif._items ||
                    [selectedNotif],
                  null,
                  2
                )}
              </pre>
            )}

            {/* MODAL ERROR */}

            {error && (
              <p
                role="alert"
                style={{
                  color: "#dc2626",
                  fontSize: "12px",
                }}
              >
                {error}
              </p>
            )}

            {/* MODAL FOOTER */}

            <div
              style={{
                display: "flex",
                justifyContent: "flex-end",
                gap: "10px",
                marginTop: "14px",
              }}
            >
              {isUnread(selectedNotif) && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={() =>
                    markAsRead(selectedNotif)
                  }
                  style={{
                    ...buttonStyle,
                    background: "#0284c7",
                    color: "#ffffff",
                  }}
                >
                  {busy
                    ? "Chargement..."
                    : "Marquer comme lu"}
                </button>
              )}

              <button
                type="button"
                onClick={() =>
                  setSelectedNotif(null)
                }
                style={{
                  ...buttonStyle,
                  background: "#0f172a",
                  color: "#ffffff",
                }}
              >
                Fermer
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}
