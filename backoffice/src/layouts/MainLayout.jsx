
import {
  useEffect,
  useRef,
  useState,
} from "react";

import {
  NavLink,
  Outlet,
  useNavigate,
} from "react-router-dom";

import {
  LayoutDashboard,
  Users,
  ArrowLeftRight,
  LogOut,
  Bell,
  Wallet,
  UserPlus,
  ShieldCheck,
  X,
  Wifi,
  WifiOff,
} from "lucide-react";

import {
  socket,
  SOCKET_EVENTS,
} from "../services/socket";

import {
  clearSession,
  notificationApi,
} from "../services/api";

// ==========================================
// NOTIFICATION CONFIGURATION
// ==========================================

const EVENT_CONFIG = {
  CUSTOMER_CREATED: {
    title: "Nouveau client",
    icon: UserPlus,
    color: "#2563eb",
  },

  CUSTOMER_APPROVED: {
    title: "Client approuvé",
    icon: Users,
    color: "#16a34a",
  },

  CUSTOMER_REJECTED: {
    title: "Client rejeté",
    icon: Users,
    color: "#dc2626",
  },

  CUSTOMER_UPDATED: {
    title: "Client modifié",
    icon: Users,
    color: "#2563eb",
  },

  CUSTOMER_DELETED: {
    title: "Client supprimé",
    icon: Users,
    color: "#dc2626",
  },

  ACCOUNT_CREATED: {
    title: "Nouveau compte bancaire",
    icon: Wallet,
    color: "#7c3aed",
  },

  ACCOUNT_ACTIVATED: {
    title: "Compte activé",
    icon: Wallet,
    color: "#16a34a",
  },

  ACCOUNT_BLOCKED: {
    title: "Compte bloqué",
    icon: ShieldCheck,
    color: "#dc2626",
  },

  ACCOUNT_CLOSED: {
    title: "Compte fermé",
    icon: Wallet,
    color: "#dc2626",
  },

  ACCOUNT_PENDING: {
    title: "Compte en attente",
    icon: Wallet,
    color: "#d97706",
  },

  TRANSFER_COMPLETED: {
    title: "Virement effectué",
    icon: ArrowLeftRight,
    color: "#059669",
  },

  TRANSFER_SENT: {
    title: "Virement envoyé",
    icon: ArrowLeftRight,
    color: "#059669",
  },

  TRANSFER_RECEIVED: {
    title: "Virement reçu",
    icon: ArrowLeftRight,
    color: "#059669",
  },

  VIREMENT: {
    title: "Nouveau virement",
    icon: ArrowLeftRight,
    color: "#059669",
  },

  DEPOT: {
    title: "Nouveau dépôt",
    icon: Wallet,
    color: "#16a34a",
  },

  RETRAIT: {
    title: "Nouveau retrait",
    icon: Wallet,
    color: "#d97706",
  },

  PASSWORD_CHANGED: {
    title: "Mot de passe modifié",
    icon: ShieldCheck,
    color: "#7c3aed",
  },

  PIN_CHANGED: {
    title: "Code PIN modifié",
    icon: ShieldCheck,
    color: "#7c3aed",
  },
};

const DEFAULT_EVENT_CONFIG = {
  title: "Nouvelle notification",
  icon: Bell,
  color: "#0284c7",
};

// ==========================================
// HELPER FUNCTIONS
// ==========================================

function getSavedUser() {
  try {
    return JSON.parse(
      localStorage.getItem("adminUser") || "null"
    );
  } catch {
    return null;
  }
}

function isTransactionEvent(payload) {
  const type = String(
    payload?.type || ""
  ).toUpperCase();

  const category = String(
    payload?.category || ""
  ).toUpperCase();

  return (
    category === "TRANSACTION" ||
    type.startsWith("TRANSFER_") ||
    type.startsWith("TRANSACTION_") ||
    [
      "VIREMENT",
      "DEPOT",
      "RETRAIT",
      "DEPOSIT",
      "WITHDRAWAL",
    ].includes(type) ||
    Boolean(payload?.transactionReference)
  );
}

function normalizeNotification(payload) {
  if (!payload || typeof payload !== "object") {
    return null;
  }

  const notification =
    payload.notification || payload;

  const type = String(
    notification.type || "GENERAL"
  ).toUpperCase();

  const config =
    EVENT_CONFIG[type] ||
    DEFAULT_EVENT_CONFIG;

  return {
    id: notification.id ?? null,

    type,

    category:
      notification.category || "GENERAL",

    title:
      notification.title || config.title,

    message:
      notification.message ||
      "Un nouvel événement a été enregistré.",

    reference:
      notification.transactionReference ||
      notification.eventReference ||
      notification.reference ||
      null,

    transactionReference:
      notification.transactionReference || null,

    customerId:
      notification.customerId ?? null,

    accountNumber:
      notification.accountNumber || null,

    sourceService:
      notification.sourceService || null,

    amount:
      notification.amount ?? null,

    currency:
      notification.currency || "TND",

    from:
      notification.from ||
      notification.sourceAccount ||
      notification.senderAccountNumber ||
      null,

    to:
      notification.to ||
      notification.destinationAccount ||
      notification.recipientAccountNumber ||
      null,

    createdAt:
      notification.createdAt ||
      new Date().toISOString(),

    icon: config.icon,

    color: config.color,
  };
}

// ==========================================
// MAIN LAYOUT
// ==========================================

export default function MainLayout({
  onNewTransfer,
  onLogout,
}) {
  const navigate = useNavigate();

  const [liveAlert, setLiveAlert] =
    useState(null);

  const [connected, setConnected] =
    useState(() => socket.isConnected());

  const [notificationCount, setNotificationCount] =
    useState(0);

  const toastTimerRef = useRef(null);

  const refreshTimerRef = useRef(null);

  const recentEventsRef = useRef(new Map());

  const onNewTransferRef = useRef(onNewTransfer);

  const activeRef = useRef(false);

  const countRequestRef = useRef(0);

  const savedUser = getSavedUser();

  const adminEmail =
    savedUser?.email || "Admin";

  // ========================================
  // KEEP CALLBACK UPDATED
  // ========================================

  useEffect(() => {
    onNewTransferRef.current = onNewTransfer;
  }, [onNewTransfer]);

  // ========================================
  // WEBSOCKET AND NOTIFICATIONS
  // ========================================

  useEffect(() => {
    activeRef.current = true;

    // ======================================
    // LOAD UNREAD COUNT
    // ======================================

    const refreshNotificationCount = async () => {
      const requestId =
        ++countRequestRef.current;

      try {
        const count =
          await notificationApi.getUnreadCount();

        if (
          activeRef.current &&
          requestId === countRequestRef.current
        ) {
          setNotificationCount(count);
        }
      } catch (error) {
        console.warn(
          "Notification count unavailable:",
          error.message
        );
      }
    };

    // ======================================
    // DEBOUNCED REFRESH
    // ======================================

    const scheduleRefresh = () => {
      if (refreshTimerRef.current) {
        clearTimeout(refreshTimerRef.current);
      }

      refreshTimerRef.current = setTimeout(() => {
        refreshTimerRef.current = null;

        refreshNotificationCount();

        window.dispatchEvent(
          new CustomEvent(
            "d17:notifications-refresh"
          )
        );
      }, 250);
    };

    // ======================================
    // PREVENT DUPLICATE LIVE ALERTS
    // ======================================

    const isDuplicate = (notification) => {
      const now = Date.now();

      const events = recentEventsRef.current;

      // Remove expired references

      for (const [key, timestamp] of events) {
        if (now - timestamp > 30000) {
          events.delete(key);
        }
      }

      let key;

      if (
        isTransactionEvent(notification) &&
        notification.reference
      ) {
        key =
          `transaction:${notification.reference}`;
      } else if (notification.id != null) {
        key = `id:${notification.id}`;
      } else if (notification.reference) {
        key =
          `${notification.type}:${notification.reference}`;
      } else {
        return false;
      }

      if (events.has(key)) {
        return true;
      }

      events.set(key, now);

      return false;
    };

    // ======================================
    // DISPLAY LIVE ALERT
    // ======================================

    const triggerAlert = (payload) => {
      const notification =
        normalizeNotification(payload);

      if (!notification) return;

      if (isDuplicate(notification)) return;

      if (toastTimerRef.current) {
        clearTimeout(toastTimerRef.current);
      }

      setLiveAlert(notification);

      toastTimerRef.current = setTimeout(() => {
        setLiveAlert(null);

        toastTimerRef.current = null;
      }, 6000);
    };

    // ======================================
    // CONNECTION EVENTS
    // ======================================

    const handleConnect = () => {
      setConnected(true);

      scheduleRefresh();
    };

    const handleDisconnect = () => {
      setConnected(false);
    };

    // ======================================
    // NEW NOTIFICATION
    // ======================================

    const handleNotificationEvent = (payload) => {
      if (!payload || typeof payload !== "object") {
        return;
      }

      const notification =
        payload.notification || payload;

      // Do not display customer-only notifications

      if (
        notification.recipientRole === "CUSTOMER"
      ) {
        return;
      }

      triggerAlert(notification);

      if (isTransactionEvent(notification)) {
        onNewTransferRef.current?.(notification);
      }
    };

    // ======================================
    // LEGACY TRANSFER EVENT
    // ======================================

    const handleNewTransfer = (payload) => {
      if (!payload || typeof payload !== "object") {
        return;
      }

      triggerAlert({
        ...payload,

        type: payload.type || "VIREMENT",

        category: "TRANSACTION",

        message:
          payload.message ||
          "Un nouveau virement a été effectué.",
      });

      onNewTransferRef.current?.(payload);

      scheduleRefresh();
    };

    // ======================================
    // LEGACY TRANSACTION EVENT
    // ======================================

    const handleTransactionEvent = (payload) => {
      if (!payload || typeof payload !== "object") {
        return;
      }

      triggerAlert({
        ...payload,

        type: payload.type || "TRANSACTION",

        category: "TRANSACTION",

        message:
          payload.message ||
          "Une nouvelle opération a été enregistrée.",
      });

      onNewTransferRef.current?.(payload);

      scheduleRefresh();
    };

    // ======================================
    // REGISTER LISTENERS
    // ======================================

    const cleanups = [
      socket.on(
        SOCKET_EVENTS.CONNECT,
        handleConnect
      ),

      socket.on(
        SOCKET_EVENTS.DISCONNECT,
        handleDisconnect
      ),

      socket.on(
        SOCKET_EVENTS.NOTIFICATION,
        handleNotificationEvent
      ),

      socket.on(
        SOCKET_EVENTS.NOTIFICATIONS_REFRESH,
        scheduleRefresh
      ),

      socket.on(
        "new_transfer",
        handleNewTransfer
      ),

      socket.on(
        "TRANSACTION",
        handleTransactionEvent
      ),
    ];

    // Connect after registering listeners

    socket.connect();

    setConnected(socket.isConnected());

    refreshNotificationCount();

    // ======================================
    // CLEANUP
    // ======================================

    return () => {
      activeRef.current = false;

      countRequestRef.current++;

      cleanups.forEach((cleanup) => {
        cleanup?.();
      });

      if (toastTimerRef.current) {
        clearTimeout(toastTimerRef.current);

        toastTimerRef.current = null;
      }

      if (refreshTimerRef.current) {
        clearTimeout(refreshTimerRef.current);

        refreshTimerRef.current = null;
      }

      socket.disconnect();
    };
  }, []);

  // ========================================
  // CLOSE TOAST
  // ========================================

  const closeLiveAlert = () => {
    if (toastTimerRef.current) {
      clearTimeout(toastTimerRef.current);

      toastTimerRef.current = null;
    }

    setLiveAlert(null);
  };

  // ========================================
  // LOGOUT
  // ========================================

  const handleLogout = () => {
    activeRef.current = false;

    countRequestRef.current++;

    closeLiveAlert();

    socket.disconnect();

    clearSession();

    onLogout?.();

    navigate("/login", {
      replace: true,
    });
  };

  const AlertIcon =
    liveAlert?.icon || Bell;

  // ========================================
  // RENDER
  // ========================================

  return (
    <div className="layout">

      {/* SIDEBAR */}

      <aside className="sidebar">
        <h2>PayAdmin D17</h2>

        <NavLink
          to="/"
          end
          className="nav-link"
        >
          <LayoutDashboard size={18} />

          Tableau de bord
        </NavLink>

        <NavLink
          to="/transactions"
          className="nav-link"
        >
          <ArrowLeftRight size={18} />

          Transferts & Opérations
        </NavLink>

        <NavLink
          to="/customers"
          className="nav-link"
        >
          <Users size={18} />

          Clients & Portefeuilles
        </NavLink>
      </aside>

      {/* MAIN WRAPPER */}

      <div className="main-wrapper">

        {/* NAVBAR */}

        <header className="navbar">
          <div>
            <h3>
              Gestion du Portefeuille Numérique
            </h3>

            <small
              style={{
                color: "#64748b",
              }}
            >
              {adminEmail}
            </small>
          </div>

          <div
            style={{
              display: "flex",
              alignItems: "center",
              gap: "12px",
            }}
          >

            {/* WEBSOCKET STATUS */}

            <div
              title={
                connected
                  ? "WebSocket connecté"
                  : "WebSocket déconnecté"
              }
              style={{
                display: "flex",
                alignItems: "center",
                gap: "6px",
                padding: "7px 10px",
                borderRadius: "8px",
                background: connected
                  ? "#ecfdf5"
                  : "#fef2f2",
                color: connected
                  ? "#059669"
                  : "#dc2626",
                fontSize: "11px",
                fontWeight: 600,
              }}
            >
              {connected ? (
                <Wifi size={15} />
              ) : (
                <WifiOff size={15} />
              )}

              {connected
                ? "En direct"
                : "Hors ligne"}
            </div>

            {/* LOGOUT BUTTON */}

            <button
              type="button"
              className="btn btn-danger"
              onClick={handleLogout}
              style={{
                display: "flex",
                alignItems: "center",
                gap: "6px",
              }}
            >
              <LogOut size={16} />

              <span>Déconnexion</span>
            </button>
          </div>
        </header>

        {/* PAGE CONTENT */}

        <main className="content">
          <Outlet
            context={{
              notificationCount,

              socketConnected: connected,
            }}
          />
        </main>
      </div>

      {/* LIVE NOTIFICATION TOAST */}

      {liveAlert && (
        <div
          role="status"
          aria-live="polite"
          style={{
            position: "fixed",
            right: "24px",
            bottom: "24px",
            width: "360px",
            maxWidth: "calc(100vw - 48px)",
            background: "#ffffff",
            border: "1px solid #e2e8f0",
            borderLeft:
              `4px solid ${liveAlert.color}`,
            borderRadius: "12px",
            padding: "16px",
            boxShadow:
              "0 12px 35px rgba(15,23,42,0.18)",
            zIndex: 200,
          }}
        >
          {/* TOAST HEADER */}

          <div
            style={{
              display: "flex",
              alignItems: "center",
              gap: "10px",
            }}
          >
            <div
              style={{
                width: "40px",
                height: "40px",
                borderRadius: "10px",
                background:
                  `${liveAlert.color}15`,
                color: liveAlert.color,
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                flexShrink: 0,
              }}
            >
              <AlertIcon size={21} />
            </div>

            <div
              style={{
                flex: 1,
              }}
            >
              <strong
                style={{
                  color: "#0f172a",
                  fontSize: "14px",
                }}
              >
                {liveAlert.title}
              </strong>

              <div
                style={{
                  fontSize: "11px",
                  color: "#64748b",
                  marginTop: "4px",
                }}
              >
                {liveAlert.sourceService ||
                  "Notification D17"}
              </div>
            </div>

            <button
              type="button"
              aria-label="Fermer la notification"
              onClick={closeLiveAlert}
              style={{
                background: "transparent",
                border: "none",
                color: "#64748b",
                cursor: "pointer",
              }}
            >
              <X size={18} />
            </button>
          </div>

          {/* MESSAGE */}

          <p
            style={{
              margin: "12px 0 8px",
              fontSize: "13px",
              lineHeight: "1.6",
              color: "#334155",
            }}
          >
            {liveAlert.message}
          </p>

          {/* OPTIONAL DETAILS */}

          <div
            style={{
              fontSize: "12px",
              lineHeight: "1.8",
              color: "#475569",
            }}
          >
            {liveAlert.customerId != null && (
              <div>
                <b>Client ID :</b>{" "}
                {liveAlert.customerId}
              </div>
            )}

            {liveAlert.accountNumber && (
              <div>
                <b>Compte :</b>{" "}
                {liveAlert.accountNumber}
              </div>
            )}

            {liveAlert.amount != null &&
              liveAlert.amount !== "" && (
                <div>
                  <b>Montant :</b>{" "}

                  <span
                    style={{
                      color: "#059669",
                      fontWeight: 700,
                    }}
                  >
                    {liveAlert.amount}{" "}
                    {liveAlert.currency}
                  </span>
                </div>
              )}

            {liveAlert.from && (
              <div>
                <b>De :</b> {liveAlert.from}
              </div>
            )}

            {liveAlert.to && (
              <div>
                <b>Vers :</b> {liveAlert.to}
              </div>
            )}

            {liveAlert.reference && (
              <div
                style={{
                  overflowWrap: "anywhere",
                }}
              >
                <b>Référence :</b>{" "}
                {liveAlert.reference}
              </div>
            )}
          </div>

          {/* TOAST FOOTER */}

          <div
            style={{
              marginTop: "12px",
              paddingTop: "8px",
              borderTop: "1px solid #e2e8f0",
              fontSize: "11px",
              color: "#94a3b8",
            }}
          >
            À l'instant · PayAdmin D17
          </div>
        </div>
      )}
    </div>
  );
}
