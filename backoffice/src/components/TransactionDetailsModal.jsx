export default function TransactionDetailsModal({
  selectedTx,
  onClose,
  relatedNotifications = [],
  getSourceAccount,
  getDestinationAccount,
}) {
  if (!selectedTx) return null;

  const opType = String(
    selectedTx.type || selectedTx.operation || selectedTx.operationType || ""
  ).toUpperCase();

  const isDepot = opType === "DEPOT" || opType === "DEPOSIT";

  const sourceValue =
    typeof getSourceAccount === "function"
      ? getSourceAccount(selectedTx)
      : selectedTx.accountNumber ||
        selectedTx.sourceAccount ||
        selectedTx.fromAccount ||
        "-";

  const destinationValue = isDepot
    ? "admin"
    : typeof getDestinationAccount === "function"
      ? getDestinationAccount(selectedTx) || "-"
      : selectedTx.recipientAccountNumber ||
        selectedTx.destinationAccount ||
        selectedTx.toAccount ||
        "-";

  const numericAmount = Number(selectedTx.amount);
  const formattedAmount = Number.isFinite(numericAmount)
    ? Number.isInteger(numericAmount)
      ? String(numericAmount)
      : numericAmount.toFixed(2)
    : selectedTx.amount ?? "-";

  const currency = selectedTx.currency || "TND";

  const formattedDate = selectedTx.createdAt
    ? (() => {
        const d = new Date(selectedTx.createdAt);
        return Number.isNaN(d.getTime())
          ? selectedTx.createdAt
          : d.toLocaleString("fr-FR");
      })()
    : "-";

  return (
    <div
      onClick={onClose}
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
            Détails {isDepot ? "du dépôt" : "du transfert"} #{selectedTx.id ?? ""}
          </h3>
          <button
            type="button"
            onClick={onClose}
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
          <strong>Type :</strong> {selectedTx.type || selectedTx.operation || "-"}
        </p>
        <p>
          <strong>Compte source (Envoyeur) :</strong> {sourceValue || "-"}
        </p>
        <p>
          <strong>Compte destination (Destinataire) :</strong> {destinationValue}
        </p>
        <p>
          <strong>Montant :</strong> {formattedAmount} {currency}
        </p>
        <p>
          <strong>Statut :</strong> {selectedTx.status || "Terminé"}
        </p>
        <p>
          <strong>Date de création :</strong> {formattedDate}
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
                  <em>({n.status || "-"})</em>
                </li>
              ))}
            </ul>
          </div>
        )}

        <div style={{ marginTop: "20px", textAlign: "right" }}>
          <button
            type="button"
            onClick={onClose}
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
  );
}