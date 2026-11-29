
import {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";

import { socket, SOCKET_EVENTS } from "../services/socket";
import { adminApi, notificationApi } from "../services/api";

import NotificationsPanel from "../components/NotificationsPanel";
import WeeklyStatsModal from "../components/WeeklyStatsModal";
import PaymentModal from "../components/PaymentModal";
import TransactionDetailsModal from "../components/TransactionDetailsModal";

// ==========================================
// API CONFIGURATION
// ==========================================

const TRANSACTIONS_URL =
  (import.meta.env.VITE_TRANSACTION_API_URL ||
    "http://localhost:8083").replace(/\/+$/, "") +
  "/api/transactions";

const CUSTOMERS_URL =
  (import.meta.env.VITE_CUSTOMER_API_URL ||
    "http://localhost:8081").replace(/\/+$/, "") +
  "/api/customers";

const ACCOUNTS_URL =
  (import.meta.env.VITE_ACCOUNT_API_URL ||
    "http://localhost:8082").replace(/\/+$/, "") +
  "/api/accounts";

const REFRESH_INTERVAL = 30000;

// ==========================================
// HELPERS
// ==========================================

function normalizeList(data, key) {
  if (Array.isArray(data)) {
    return data;
  }

  const list =
    data?.[key] ||
    data?.content ||
    data?.data ||
    [];

  return Array.isArray(list) ? list : [];
}

function sortNewestFirst(items) {
  return [...items].sort((a, b) => {
    const idDiff =
      Number(b?.id ?? 0) -
      Number(a?.id ?? 0);

    if (idDiff !== 0) return idDiff;

    const timeA = new Date(
      a?.createdAt ||
      a?.timestamp ||
      a?.date ||
      0
    ).getTime();

    const timeB = new Date(
      b?.createdAt ||
      b?.timestamp ||
      b?.date ||
      0
    ).getTime();

    return (
      (Number.isNaN(timeB) ? 0 : timeB) -
      (Number.isNaN(timeA) ? 0 : timeA)
    );
  });
}

function getTxKey(tx, idx = 0) {
  if (tx?.id != null) {
    return `id-${tx.id}`;
  }

  if (tx?.transactionReference) {
    return `ref-${tx.transactionReference}`;
  }

  if (tx?.reference) {
    return `r-${tx.reference}`;
  }

  return `idx-${idx}-${tx?.createdAt || ""}-${tx?.amount || ""}`;
}

function getSourceAccount(tx) {
  return (
    tx?.accountNumber ||
    tx?.sourceAccount ||
    tx?.senderAccount ||
    tx?.fromAccount ||
    tx?.from ||
    tx?.senderPhone ||
    "-"
  );
}

function getDestinationAccount(tx) {
  const opType = String(
    tx?.type ||
    tx?.operation ||
    tx?.operationType ||
    tx?.txType ||
    ""
  )
    .trim()
    .toUpperCase();

  if (
    opType === "DEPOT" ||
    opType === "DEPOSIT"
  ) {
    return "admin";
  }

  const rawDest = String(
    tx?.recipientAccountNumber ||
    tx?.destinationAccount ||
    tx?.receiverAccount ||
    tx?.toAccount ||
    tx?.to ||
    tx?.receiverPhone ||
    ""
  ).trim();

  return rawDest || "-";
}

function formatTxAmount(tx) {
  const currency = tx.currency || "TND";

  const num = Number(tx.amount);

  if (!Number.isFinite(num)) {
    return `0 ${currency}`;
  }

  return `${Number.isInteger(num)
    ? num
    : num.toFixed(2)} ${currency}`;
}

// ==========================================
// DASHBOARD
// ==========================================

export default function Dashboard({
  transactions = [],
}) {
  // ========================================
  // STATE
  // ========================================

  const [apiTransactions, setApiTransactions] =
    useState([]);

  const [loadingTransactions, setLoadingTransactions] =
    useState(false);

  const [customers, setCustomers] =
    useState([]);

  const [notifications, setNotifications] =
    useState([]);

  const [showNotifs, setShowNotifs] =
    useState(false);

  const [selectedTxId, setSelectedTxId] =
    useState(null);

  const [showStatsModal, setShowStatsModal] =
    useState(false);

  const [selectedCustomerId, setSelectedCustomerId] =
    useState("ALL");

  const [customerAccountsMap, setCustomerAccountsMap] =
    useState({});

  const [loadingStats, setLoadingStats] =
    useState(false);

  const [showPaymentModal, setShowPaymentModal] =
    useState(false);

  const [notificationError, setNotificationError] =
    useState("");

  const [transactionError, setTransactionError] =
    useState("");

  const [customerError, setCustomerError] =
    useState("");

  // ========================================
  // REQUEST MANAGEMENT
  // ========================================

  const activeRef = useRef(false);

  const notificationRequestRef = useRef(0);

  const transactionRequestRef = useRef(0);

  const customerRequestRef = useRef(0);

  const refreshTimerRef = useRef(null);

  const paymentTimerRef = useRef(null);

  // ========================================
  // LOAD ADMIN NOTIFICATIONS
  // ========================================

  const loadNotifications = useCallback(async () => {
    const requestId =
      ++notificationRequestRef.current;

    try {
      const data =
        await notificationApi.getAll();

      const list = normalizeList(
        data,
        "notifications"
      );

      // Prevent outdated requests from
      // overwriting more recent data

      if (
        activeRef.current &&
        requestId === notificationRequestRef.current
      ) {
        setNotifications(
          sortNewestFirst(list)
        );

        setNotificationError("");
      }

      return list;

    } catch (error) {
      if (
        activeRef.current &&
        requestId === notificationRequestRef.current
      ) {
        setNotificationError(
          error?.message ||
          "Impossible de charger les notifications."
        );
      }

      return null;
    }
  }, []);

  // ========================================
  // LOAD TRANSACTIONS
  // ========================================

  const loadTransactions = useCallback(async () => {
    const requestId =
      ++transactionRequestRef.current;

    setLoadingTransactions(true);

    try {
      const data =
        await adminApi.getTransactions();

      const list = normalizeList(
        data,
        "transactions"
      );

      if (
        activeRef.current &&
        requestId === transactionRequestRef.current
      ) {
        setApiTransactions(
          sortNewestFirst(list)
        );

        setTransactionError("");
      }

      return list;

    } catch (error) {
      if (
        activeRef.current &&
        requestId === transactionRequestRef.current
      ) {
        setTransactionError(
          error?.message ||
          "Impossible de charger les transactions."
        );
      }

      return null;

    } finally {
      if (
        activeRef.current &&
        requestId === transactionRequestRef.current
      ) {
        setLoadingTransactions(false);
      }
    }
  }, []);

  // ========================================
  // LOAD CUSTOMERS AND ACCOUNTS
  // ========================================

  const loadCustomersAndAccounts = useCallback(
    async (showSpinner = false) => {
      const requestId =
        ++customerRequestRef.current;

      if (showSpinner) {
        setLoadingStats(true);
      }

      try {
        const data =
          await adminApi.getCustomers();

        const custList = normalizeList(
          data,
          "customers"
        );

        if (
          !activeRef.current ||
          requestId !== customerRequestRef.current
        ) {
          return;
        }

        setCustomers(custList);

        const results = await Promise.allSettled(
          custList.map(async (customer) => {
            const accounts =
              await adminApi.getCustomerAccounts(
                customer.id
              );

            return [
              String(customer.id),
              normalizeList(accounts, "accounts"),
            ];
          })
        );

        if (
          !activeRef.current ||
          requestId !== customerRequestRef.current
        ) {
          return;
        }

        setCustomerAccountsMap((previous) => {
          const next = {};

          results.forEach((result, index) => {
            const customerId = String(
              custList[index].id
            );

            if (result.status === "fulfilled") {
              const [id, accounts] = result.value;

              next[id] = accounts;
            } else {
              next[customerId] =
                previous[customerId] || [];
            }
          });

          return next;
        });

        const failedAccounts = results.filter(
          (result) => result.status === "rejected"
        ).length;

        setCustomerError(
          failedAccounts > 0
            ? "Certains comptes bancaires sont temporairement indisponibles."
            : ""
        );

      } catch (error) {
        if (
          activeRef.current &&
          requestId === customerRequestRef.current
        ) {
          setCustomerError(
            error?.message ||
            "Impossible de charger les clients."
          );
        }

      } finally {
        if (
          activeRef.current &&
          requestId === customerRequestRef.current
        ) {
          setLoadingStats(false);
        }
      }
    },
    []
  );

  // ========================================
  // REFRESH ALL DASHBOARD DATA
  // ========================================

  const refreshDashboard = useCallback(async () => {
    await Promise.allSettled([
      loadTransactions(),
      loadNotifications(),
      loadCustomersAndAccounts(false),
    ]);
  }, [
    loadTransactions,
    loadNotifications,
    loadCustomersAndAccounts,
  ]);

  // ========================================
  // WEBSOCKET REAL-TIME SYNCHRONIZATION
  // ========================================

  useEffect(() => {
    activeRef.current = true;

    // Initial loading

    refreshDashboard();

    // Group multiple WebSocket events
    // into a single dashboard refresh

    const scheduleRefresh = () => {
      if (refreshTimerRef.current) {
        clearTimeout(refreshTimerRef.current);
      }

      refreshTimerRef.current = setTimeout(() => {
        refreshTimerRef.current = null;

        if (activeRef.current) {
          refreshDashboard();
        }
      }, 300);
    };

    // Listen to unified notification events

    const unsubscribeNotifications =
      socket.on(
        SOCKET_EVENTS.NOTIFICATIONS_REFRESH,
        scheduleRefresh
      );

    // Preserve compatibility with
    // legacy transaction events

    const unsubscribeTransactions =
      socket.on(
        "TRANSACTION",
        scheduleRefresh
      );

    const unsubscribeTransfers =
      socket.on(
        "new_transfer",
        scheduleRefresh
      );

    // MainLayout owns the WebSocket connection.
    // Dashboard only subscribes to events.

    // Fallback refresh every 30 seconds

    const intervalId = setInterval(() => {
      loadNotifications();
    }, REFRESH_INTERVAL);

    // Cleanup

    return () => {
      activeRef.current = false;

      notificationRequestRef.current++;
      transactionRequestRef.current++;
      customerRequestRef.current++;

      clearInterval(intervalId);

      unsubscribeNotifications?.();
      unsubscribeTransactions?.();
      unsubscribeTransfers?.();

      if (refreshTimerRef.current) {
        clearTimeout(refreshTimerRef.current);
        refreshTimerRef.current = null;
      }

      if (paymentTimerRef.current) {
        clearTimeout(paymentTimerRef.current);
        paymentTimerRef.current = null;
      }
    };
  }, [
    refreshDashboard,
    loadNotifications,
  ]);

  // ========================================
  // MERGE TRANSACTIONS WITHOUT DUPLICATES
  // ========================================

  const allTransactions = useMemo(() => {
    const unique = new Map();

    [
      ...apiTransactions,
      ...transactions,
    ].forEach((tx, index) => {
      const key = getTxKey(tx, index);

      if (!unique.has(key)) {
        unique.set(key, tx);
      }
    });

    return sortNewestFirst(
      Array.from(unique.values())
    );
  }, [
    apiTransactions,
    transactions,
  ]);

  // ========================================
  // SELECTED TRANSACTION
  // ========================================

  const selectedTx = useMemo(() => {
    if (!selectedTxId) {
      return null;
    }

    return (
      allTransactions.find(
        (tx, index) =>
          getTxKey(tx, index) === selectedTxId
      ) || null
    );
  }, [
    allTransactions,
    selectedTxId,
  ]);

  // ========================================
  // DASHBOARD STATISTICS
  // ========================================

  const totalVolume = useMemo(() => {
    return allTransactions.reduce(
      (sum, tx) => {
        const amount = Number(tx.amount || 0);

        return sum + (
          Number.isFinite(amount)
            ? amount
            : 0
        );
      },
      0
    );
  }, [allTransactions]);

  // ========================================
  // UNREAD NOTIFICATIONS
  // ========================================

  const unreadCount = useMemo(() => {
    const groups = new Set();

    notifications.forEach((notification, index) => {
      const unread =
        String(
          notification.status || ""
        ).toUpperCase() !== "READ" &&
        notification.read !== true &&
        notification.isRead !== true;

      if (!unread) return;

      const category = String(
        notification.category || ""
      ).toUpperCase();

      const type = String(
        notification.type || ""
      ).toUpperCase();

      const transactionReference = String(
        notification.transactionReference ||
        notification.reference ||
        ""
      ).trim();

      const isTransaction =
        category === "TRANSACTION" ||
        (
          ![
            "CUSTOMER",
            "ACCOUNT",
            "SECURITY",
            "GENERAL",
          ].includes(category) &&
          (
            type.startsWith("TRANSFER_") ||
            type.startsWith("TRANSACTION_") ||
            [
              "VIREMENT",
              "DEPOT",
              "RETRAIT",
              "DEPOSIT",
              "WITHDRAWAL",
            ].includes(type) ||
            Boolean(notification.transactionReference)
          )
        );

      let key;

      if (isTransaction && transactionReference) {
        key = `transaction:${transactionReference}`;
      } else if (notification.eventReference) {
        key = `event:${String(
          notification.eventReference
        ).trim()}:${notification.type}`;
      } else if (notification.id != null) {
        key = `id:${notification.id}`;
      } else {
        key = `index:${index}`;
      }

      groups.add(key);
    });

    return groups.size;
  }, [notifications]);

  // ========================================
  // RELATED NOTIFICATIONS
  // ========================================

  const relatedNotifications = useMemo(() => {
    if (!selectedTx) {
      return [];
    }

    const reference =
      selectedTx.transactionReference ||
      selectedTx.reference;

    if (!reference) {
      return [];
    }

    return notifications.filter(
      (notification) =>
        notification.transactionReference ===
        reference
    );
  }, [
    selectedTx,
    notifications,
  ]);

  // ========================================
  // OPEN NOTIFICATIONS
  // ========================================

  const handleOpenNotifications = () => {
    setShowNotifs((previous) => !previous);

    loadNotifications();
    loadTransactions();
    loadCustomersAndAccounts(false);
  };

  // ========================================
  // PAYMENT SUCCESS
  // ========================================

  const handlePaymentSuccess = () => {
    refreshDashboard();

    if (paymentTimerRef.current) {
      clearTimeout(paymentTimerRef.current);
    }

    // Recover notifications that may be
    // registered shortly after payment

    paymentTimerRef.current = setTimeout(() => {
      paymentTimerRef.current = null;

      if (activeRef.current) {
        loadTransactions();
        loadNotifications();
      }
    }, 400);
  };

  // ========================================
  // RENDER
  // ========================================

  return (
    <div>

      {/* DASHBOARD HEADER */}

      <div
        style={{
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          marginBottom: "20px",
          position: "relative",
          flexWrap: "wrap",
          gap: "10px",
        }}
      >
        <div
          style={{
            display: "flex",
            alignItems: "center",
            gap: "10px",
          }}
        >
          <h2 style={{ margin: 0 }}>
            Tableau de bord
          </h2>
        </div>

        {/* HEADER ACTIONS */}

        <div
          style={{
            display: "flex",
            gap: "10px",
            alignItems: "center",
            flexWrap: "wrap",
          }}
        >

          {/* REFRESH BUTTON */}

          <button
            type="button"
            onClick={refreshDashboard}
            disabled={loadingTransactions}
            style={{
              background: "#e2e8f0",
              color: "#0f172a",
              border: "none",
              borderRadius: "8px",
              padding: "8px 12px",
              fontWeight: 600,
              cursor: loadingTransactions
                ? "not-allowed"
                : "pointer",
              opacity: loadingTransactions
                ? 0.6
                : 1,
            }}
          >
            {loadingTransactions
              ? "Actualisation..."
              : "Actualiser BD"}
          </button>

          {/* STATISTICS BUTTON */}

          <button
            type="button"
            onClick={() => {
              setShowStatsModal(true);

              loadCustomersAndAccounts(true);
            }}
            style={{
              background: "#0f172a",
              color: "#ffffff",
              border: "none",
              borderRadius: "8px",
              padding: "8px 14px",
              fontWeight: 600,
              cursor: "pointer",
            }}
          >
            Statistiques
          </button>

          {/* PAYMENT BUTTON */}

          <button
            type="button"
            onClick={() =>
              setShowPaymentModal(true)
            }
            style={{
              background: "#16a34a",
              color: "#ffffff",
              border: "none",
              borderRadius: "8px",
              padding: "8px 14px",
              fontWeight: 600,
              cursor: "pointer",
            }}
          >
            Paiement / Dépôt
          </button>

          {/* NOTIFICATIONS PANEL */}

          <NotificationsPanel
            notifications={notifications}

            setNotifications={setNotifications}

            showNotifs={showNotifs}

            setShowNotifs={setShowNotifs}

            unreadCount={unreadCount}

            onOpenNotifications={
              handleOpenNotifications
            }

            onNotificationsChanged={async () => {
              const result =
                await loadNotifications();

              if (result === null) {
                throw new Error(
                  "Impossible de synchroniser les notifications."
                );
              }
            }}

            allTransactions={allTransactions}

            customers={customers}

            customerAccountsMap={
              customerAccountsMap
            }

            getSourceAccount={
              getSourceAccount
            }

            getDestinationAccount={
              getDestinationAccount
            }
          />

        </div>
      </div>

      {/* API ERROR MESSAGES */}

      {[
        notificationError,
        transactionError,
        customerError,
      ]
        .filter(Boolean)
        .map((error, index) => (
          <div
            key={`${index}-${error}`}
            role="alert"
            style={{
              background: "#fef2f2",
              border: "1px solid #fecaca",
              color: "#b91c1c",
              borderRadius: "8px",
              padding: "10px 14px",
              marginBottom: "12px",
              fontSize: "13px",
            }}
          >
            {error}
          </div>
        ))}

      {/* STATISTICS CARDS */}

      <div
        style={{
          display: "grid",
          gridTemplateColumns:
            "repeat(auto-fit, minmax(180px, 1fr))",
          gap: "16px",
          marginBottom: "24px",
        }}
      >

        <div className="card">
          <p
            style={{
              color: "#64748b",
              fontSize: "13px",
            }}
          >
            Transactions totales
          </p>

          <h3>
            {allTransactions.length}
          </h3>
        </div>

        <div className="card">
          <p
            style={{
              color: "#64748b",
              fontSize: "13px",
            }}
          >
            Volume total (TND)
          </p>

          <h3>
            {totalVolume.toFixed(2)} TND
          </h3>
        </div>

        <div className="card">
          <p
            style={{
              color: "#64748b",
              fontSize: "13px",
            }}
          >
            Clients enregistrés
          </p>

          <h3>
            {customers.length}
          </h3>
        </div>

      </div>

      {/* TRANSACTIONS TABLE */}

      <div style={{ overflowX: "auto" }}>
        <table>
          <thead>
            <tr>
              <th>Référence</th>
              <th>Source</th>
              <th>Destination</th>
              <th>Montant</th>
              <th>Statut</th>
            </tr>
          </thead>

          <tbody>

            {allTransactions.length === 0 && (
              <tr>
                <td
                  colSpan={5}
                  style={{
                    textAlign: "center",
                    color: "#64748b",
                    padding: "30px",
                  }}
                >
                  {loadingTransactions
                    ? "Chargement des transactions..."
                    : "Aucune transaction disponible."}
                </td>
              </tr>
            )}

            {allTransactions.map((tx, idx) => {
              const txKey =
                getTxKey(tx, idx);

              const status = String(
                tx.status || "COMPLETED"
              ).toUpperCase();

              const statusColor =
                status === "COMPLETED" ||
                status === "SUCCESS"
                  ? "#16a34a"
                  : status === "PENDING"
                  ? "#d97706"
                  : status === "FAILED" ||
                    status === "REJECTED"
                  ? "#dc2626"
                  : "#64748b";

              return (
                <tr
                  key={txKey}

                  onClick={() =>
                    setSelectedTxId(txKey)
                  }

                  style={{
                    cursor: "pointer",
                  }}

                  title="Cliquer pour voir les détails de la transaction"
                >
                  <td>
                    #
                    {tx.transactionReference ||
                      tx.reference ||
                      tx.id}
                  </td>

                  <td>
                    {getSourceAccount(tx)}
                  </td>

                  <td>
                    {getDestinationAccount(tx)}
                  </td>

                  <td>
                    {formatTxAmount(tx)}
                  </td>

                  <td>
                    <span
                      style={{
                        display: "inline-block",
                        color: statusColor,
                        background:
                          `${statusColor}15`,
                        borderRadius: "20px",
                        padding: "5px 10px",
                        fontSize: "11px",
                        fontWeight: 700,
                      }}
                    >
                      {tx.status || "Terminé"}
                    </span>
                  </td>
                </tr>
              );
            })}

          </tbody>
        </table>
      </div>

      {/* WEEKLY STATISTICS MODAL */}

      <WeeklyStatsModal
        show={showStatsModal}

        onClose={() =>
          setShowStatsModal(false)
        }

        loadingStats={loadingStats}

        customers={customers}

        customerAccountsMap={
          customerAccountsMap
        }

        selectedCustomerId={
          selectedCustomerId
        }

        setSelectedCustomerId={
          setSelectedCustomerId
        }

        allTransactions={
          allTransactions
        }
      />

      {/* PAYMENT MODAL */}

      <PaymentModal
        show={showPaymentModal}

        onClose={() =>
          setShowPaymentModal(false)
        }

        customersUrl={CUSTOMERS_URL}

        accountsUrl={ACCOUNTS_URL}

        transactionsUrl={TRANSACTIONS_URL}

        onPaymentSuccess={
          handlePaymentSuccess
        }
      />

      {/* TRANSACTION DETAILS MODAL */}

      <TransactionDetailsModal
        selectedTx={selectedTx}

        onClose={() =>
          setSelectedTxId(null)
        }

        relatedNotifications={
          relatedNotifications
        }

        getSourceAccount={
          getSourceAccount
        }

        getDestinationAccount={
          getDestinationAccount
        }
      />

    </div>
  );
}
