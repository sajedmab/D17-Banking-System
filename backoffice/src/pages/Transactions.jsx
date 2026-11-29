import { useEffect, useState } from "react";
import { adminApi } from "../services/api";

const NOTIFICATIONS_URL = "http://localhost:8084/api/notifications";

export default function Transactions({ liveTransactions = [] }) {
  const [apiTransactions, setApiTransactions] = useState([]);
  const [notifications, setNotifications] = useState([]);
  const [selectedTx, setSelectedTx] = useState(null);
  const [search, setSearch] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const sortNewestFirst = (items) =>
    [...items].sort((a, b) => {
      const idDiff = Number(b?.id ?? 0) - Number(a?.id ?? 0);
      if (idDiff !== 0) return idDiff;
      const timeA = new Date(
        a?.createdAt || a?.timestamp || a?.date || 0
      ).getTime();
      const timeB = new Date(
        b?.createdAt || b?.timestamp || b?.date || 0
      ).getTime();
      return (Number.isNaN(timeB) ? 0 : timeB) - (Number.isNaN(timeA) ? 0 : timeA);
    });

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError("");

    adminApi
      .getTransactions()
      .then((res) => {
        if (!active) return;
        const list = Array.isArray(res)
          ? res
          : res.transactions || res.content || res.data || [];
        setApiTransactions(sortNewestFirst(list));
      })
      .catch((err) => {
        if (!active) return;
        setError(err.message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    fetch(NOTIFICATIONS_URL)
      .then((res) => (res.ok ? res.json() : []))
      .then((data) => {
        if (!active) return;
        const list = Array.isArray(data)
          ? data
          : data.notifications || data.content || data.data || [];
        setNotifications(sortNewestFirst(list));
      })
      .catch(() => {});

    return () => {
      active = false;
    };
  }, []);

  const getTxKey = (tx, idx = 0) => {
    if (tx?.id != null) return `id-${tx.id}`;
    if (tx?.transactionReference) return `ref-${tx.transactionReference}`;
    if (tx?.reference) return `r-${tx.reference}`;
    return `idx-${idx}`;
  };

  const getSourceAccount = (tx) =>
    tx?.accountNumber ||
    tx?.sourceAccount ||
    tx?.senderAccount ||
    tx?.fromAccount ||
    tx?.from ||
    tx?.senderPhone ||
    "-";

  const getDestinationAccount = (tx) => {
    const opType = String(
      tx?.type || tx?.operation || tx?.operationType || tx?.txType || ""
    )
      .trim()
      .toUpperCase();

    if (opType === "DEPOT" || opType === "DEPOSIT") {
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
  };

  const formatAmount = (tx) => {
    const currency = tx?.currency || "TND";
    const num = Number(tx?.amount);
    if (!Number.isFinite(num)) return `0 ${currency}`;
    return `${Number.isInteger(num) ? num : num.toFixed(2)} ${currency}`;
  };

  const merged = sortNewestFirst(
    [...liveTransactions, ...apiTransactions].filter((tx, index, self) => {
      const key = getTxKey(tx, index);
      return index === self.findIndex((item, i) => getTxKey(item, i) === key);
    })
  );

  const q = search.trim().toLowerCase();
  const filtered = merged.filter((tx) => {
    if (!q) return true;
    const ref = String(
      tx?.transactionReference || tx?.reference || tx?.id || ""
    ).toLowerCase();
    const from = String(getSourceAccount(tx)).toLowerCase();
    const to = String(getDestinationAccount(tx)).toLowerCase();
    return ref.includes(q) || from.includes(q) || to.includes(q);
  });

  const relatedNotifications = selectedTx
    ? notifications.filter(
        (n) =>
          selectedTx.transactionReference &&
          n.transactionReference === selectedTx.transactionReference
      )
    : [];

  return (
    <div>
      <div
        style={{
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          marginBottom: "20px",
        }}
      >
        <h2 style={{ margin: 0 }}>Historique des transactions</h2>
        <input
          type="text"
          placeholder="Rechercher par référence ou compte..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          style={{
            padding: "8px 12px",
            borderRadius: "6px",
            border: "1px solid #cbd5e1",
            width: "280px",
          }}
        />
      </div>

      {error && (
        <p style={{ color: "#991b1b", marginBottom: "12px" }}>{error}</p>
      )}

      {loading ? (
        <p>Chargement des transactions...</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Référence</th>
              <th>Compte source</th>
              <th>Compte destination</th>
              <th>Montant</th>
              <th>Date</th>
              <th>Statut</th>
            </tr>
          </thead>
          <tbody>
            {filtered.map((tx, idx) => (
              <tr
                key={getTxKey(tx, idx)}
                onClick={() => setSelectedTx(tx)}
                style={{ cursor: "pointer" }}
                title="Cliquer pour afficher les détails"
              >
                <td>#{tx.transactionReference || tx.reference || tx.id}</td>
                <td>{getSourceAccount(tx)}</td>
                <td>{getDestinationAccount(tx)}</td>
                <td>{formatAmount(tx)}</td>
                <td>{tx.createdAt || tx.timestamp || "-"}</td>
                <td>
                  <span className="badge badge-success">
                    {tx.status || "Terminé"}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {selectedTx && (
        <div
          onClick={() => setSelectedTx(null)}
          style={{
            position: "fixed",
            inset: 0,
            background: "rgba(15, 23, 42, 0.5)",
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            padding: "16px",
            zIndex: 100,
          }}
        >
          <div
            onClick={(e) => e.stopPropagation()}
            style={{
              background: "#ffffff",
              borderRadius: "12px",
              padding: "24px",
              width: "100%",
              maxWidth: "540px",
              maxHeight: "85vh",
              overflowY: "auto",
              boxShadow: "0 20px 40px rgba(0, 0, 0, 0.2)",
            }}
          >
            <div
              style={{
                display: "flex",
                justifyContent: "space-between",
                alignItems: "center",
                marginBottom: "16px",
              }}
            >
              <h3 style={{ margin: 0 }}>
                Détails de la transaction #{selectedTx.id ?? ""}
              </h3>
              <button
                type="button"
                onClick={() => setSelectedTx(null)}
                style={{
                  background: "transparent",
                  border: "none",
                  fontSize: "18px",
                  cursor: "pointer",
                }}
              >
                ✕
              </button>
            </div>

            <p>
              <strong>Référence :</strong>{" "}
              {selectedTx.transactionReference || selectedTx.reference || "-"}
            </p>
            <p>
              <strong>Type :</strong> {selectedTx.type || "-"}
            </p>
            <p>
              <strong>Compte source :</strong> {getSourceAccount(selectedTx)}
            </p>
            <p>
              <strong>Compte destination :</strong>{" "}
              {getDestinationAccount(selectedTx)}
            </p>
            <p>
              <strong>Montant :</strong> {formatAmount(selectedTx)}
            </p>
            <p>
              <strong>Date :</strong>{" "}
              {selectedTx.createdAt || selectedTx.timestamp || "-"}
            </p>
            <p>
              <strong>Statut :</strong> {selectedTx.status || "Terminé"}
            </p>

            {relatedNotifications.length > 0 && (
              <div
                style={{
                  marginTop: "14px",
                  paddingTop: "12px",
                  borderTop: "1px solid #e2e8f0",
                }}
              >
                <strong>Notifications liées :</strong>
                <ul style={{ marginTop: "8px", paddingLeft: "18px" }}>
                  {relatedNotifications.map((n, idx) => (
                    <li key={n.id ?? idx} style={{ marginBottom: "6px" }}>
                      <strong>[{n.accountNumber || "-"}]</strong> {n.message}{" "}
                      <em>({n.status})</em>
                    </li>
                  ))}
                </ul>
              </div>
            )}

            <div style={{ marginTop: "20px", textAlign: "right" }}>
              <button
                type="button"
                onClick={() => setSelectedTx(null)}
                style={{
                  background: "#0f172a",
                  color: "#ffffff",
                  border: "none",
                  borderRadius: "8px",
                  padding: "8px 16px",
                  cursor: "pointer",
                }}
              >
                Fermer
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}