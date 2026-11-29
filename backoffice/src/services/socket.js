
const DEFAULT_WS_URL =
  import.meta.env.VITE_DASHBOARD_WS_URL ||
  "ws://localhost:8084/ws/dashboard";

const RECONNECT_DELAY_MS = 5000;

// ==========================================
// DASHBOARD EVENTS
// ==========================================

export const SOCKET_EVENTS = Object.freeze({
  CONNECT: "connect",
  DISCONNECT: "disconnect",
  ERROR: "error",
  MESSAGE: "message",

  NOTIFICATION: "NOTIFICATION",
  NOTIFICATION_UPDATED: "NOTIFICATION_UPDATED",
  NOTIFICATIONS_READ: "NOTIFICATIONS_READ",

  REGISTRATION_REQUEST: "REGISTRATION_REQUEST",
  CUSTOMER_DECISION: "CUSTOMER_DECISION",

  NOTIFICATIONS_REFRESH: "notifications:refresh",
});

// Events requiring notification refresh

const NOTIFICATION_EVENTS = new Set([
  SOCKET_EVENTS.NOTIFICATION,
  SOCKET_EVENTS.NOTIFICATION_UPDATED,
  SOCKET_EVENTS.NOTIFICATIONS_READ,
  SOCKET_EVENTS.REGISTRATION_REQUEST,
  SOCKET_EVENTS.CUSTOMER_DECISION,
]);

// ==========================================
// DASHBOARD SOCKET CLIENT
// ==========================================

class DashboardSocketClient {
  constructor(url = DEFAULT_WS_URL) {
    this.url = url;

    this.ws = null;

    this.connected = false;

    this.manualDisconnect = false;

    this.reconnectTimer = null;

    this.listeners = new Map();
  }

  // ========================================
  // CONNECT
  // ========================================

  connect(url = this.url) {
    this.url = url;

    this.manualDisconnect = false;

    if (
      this.ws &&
      (this.ws.readyState === WebSocket.OPEN ||
        this.ws.readyState === WebSocket.CONNECTING)
    ) {
      return this.ws;
    }

    this._clearReconnectTimer();

    let ws;

    try {
      ws = new WebSocket(this.url);
    } catch (error) {
      this._trigger(SOCKET_EVENTS.ERROR, error);

      this._scheduleReconnect();

      return null;
    }

    this.ws = ws;

    // ======================================
    // CONNECTION OPENED
    // ======================================

    ws.onopen = () => {
      if (this.ws !== ws) return;

      this.connected = true;

      console.info(
        "[WebSocket] Connected:",
        this.url
      );

      this._trigger(
        SOCKET_EVENTS.CONNECT,
        { url: this.url }
      );

      // Reload notifications after connection
      // to recover events missed while offline

      this._trigger(
        SOCKET_EVENTS.NOTIFICATIONS_REFRESH,
        {
          reason: "CONNECTED",
        }
      );
    };

    // ======================================
    // RECEIVE MESSAGE
    // ======================================

    ws.onmessage = (event) => {
      if (this.ws !== ws) return;

      this._handleMessage(event.data);
    };

    // ======================================
    // CONNECTION CLOSED
    // ======================================

    ws.onclose = (event) => {
      if (this.ws !== ws) return;

      this.connected = false;

      this.ws = null;

      console.info("[WebSocket] Disconnected");

      this._trigger(
        SOCKET_EVENTS.DISCONNECT,
        event
      );

      if (!this.manualDisconnect) {
        this._scheduleReconnect();
      }
    };

    // ======================================
    // CONNECTION ERROR
    // ======================================

    ws.onerror = (error) => {
      if (this.ws !== ws) return;

      console.warn(
        "[WebSocket] Connection error"
      );

      this._trigger(
        SOCKET_EVENTS.ERROR,
        error
      );
    };

    return this.ws;
  }

  // ========================================
  // HANDLE INCOMING MESSAGE
  // ========================================

  _handleMessage(rawData) {
    let parsed;

    try {
      parsed = JSON.parse(rawData);
    } catch {
      this._trigger(
        SOCKET_EVENTS.MESSAGE,
        rawData
      );

      return;
    }

    if (
      parsed &&
      typeof parsed === "object" &&
      typeof parsed.type === "string"
    ) {
      const eventType = parsed.type;

      const payload = parsed.data;

      // Preserve existing event listeners

      this._trigger(eventType, payload);

      // Refresh notifications from REST API

      if (NOTIFICATION_EVENTS.has(eventType)) {
        this._trigger(
          SOCKET_EVENTS.NOTIFICATIONS_REFRESH,
          {
            reason: eventType,
            data: payload,
          }
        );
      }
    }

    this._trigger(
      SOCKET_EVENTS.MESSAGE,
      parsed ?? rawData
    );
  }

  // ========================================
  // AUTOMATIC RECONNECTION
  // ========================================

  _scheduleReconnect() {
    if (
      this.manualDisconnect ||
      this.reconnectTimer
    ) {
      return;
    }

    this.reconnectTimer = setTimeout(() => {
      this.reconnectTimer = null;

      if (!this.manualDisconnect) {
        console.info(
          "[WebSocket] Reconnecting..."
        );

        this.connect(this.url);
      }
    }, RECONNECT_DELAY_MS);
  }

  _clearReconnectTimer() {
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);

      this.reconnectTimer = null;
    }
  }

  // ========================================
  // MANUAL DISCONNECT
  // ========================================

  disconnect() {
    this.manualDisconnect = true;

    this._clearReconnectTimer();

    const ws = this.ws;

    this.ws = null;

    this.connected = false;

    if (ws) {
      ws.onopen = null;
      ws.onmessage = null;
      ws.onclose = null;
      ws.onerror = null;

      ws.close();
    }

    this._trigger(
      SOCKET_EVENTS.DISCONNECT,
      {
        manual: true,
      }
    );
  }

  // ========================================
  // CONNECTION STATUS
  // ========================================

  isConnected() {
    return (
      this.connected &&
      this.ws?.readyState === WebSocket.OPEN
    );
  }

  // ========================================
  // REGISTER EVENT LISTENER
  // ========================================

  on(eventName, handler) {
    if (typeof handler !== "function") {
      return () => {};
    }

    if (!this.listeners.has(eventName)) {
      this.listeners.set(
        eventName,
        new Set()
      );
    }

    this.listeners
      .get(eventName)
      .add(handler);

    // Return cleanup function for React

    return () => {
      this.off(eventName, handler);
    };
  }

  // ========================================
  // REMOVE EVENT LISTENER
  // ========================================

  off(eventName, handler) {
    const handlers =
      this.listeners.get(eventName);

    if (!handlers) return;

    if (handler) {
      handlers.delete(handler);
    } else {
      handlers.clear();
    }

    if (handlers.size === 0) {
      this.listeners.delete(eventName);
    }
  }

  // ========================================
  // SUBSCRIBE TO NOTIFICATION REFRESH
  // ========================================

  onNotificationsRefresh(handler) {
    return this.on(
      SOCKET_EVENTS.NOTIFICATIONS_REFRESH,
      handler
    );
  }

  // ========================================
  // SEND MESSAGE
  // ========================================

  emit(eventName, data) {
    if (
      !this.ws ||
      this.ws.readyState !== WebSocket.OPEN
    ) {
      return false;
    }

    const payload =
      typeof data === "string"
        ? data
        : JSON.stringify({
            type: eventName,
            data,
          });

    try {
      this.ws.send(payload);

      return true;
    } catch (error) {
      this._trigger(
        SOCKET_EVENTS.ERROR,
        error
      );

      return false;
    }
  }

  // ========================================
  // TRIGGER EVENT LISTENERS
  // ========================================

  _trigger(eventName, payload) {
    const handlers =
      this.listeners.get(eventName);

    if (!handlers) return;

    for (const handler of [...handlers]) {
      try {
        handler(payload);
      } catch (error) {
        console.error(
          `[WebSocket] Listener error: ${eventName}`,
          error
        );
      }
    }
  }
}

// ==========================================
// EXPORT SINGLETON
// ==========================================

export const socket =
  new DashboardSocketClient();

// ==========================================
// CREATE CUSTOM SOCKET
// ==========================================

export function createSocket(url) {
  return url
    ? new DashboardSocketClient(url)
    : socket;
}
