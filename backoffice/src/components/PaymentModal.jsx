import { useState } from "react";

export default function PaymentModal({
  show,
  onClose,
  customersUrl,
  accountsUrl,
  transactionsUrl = "http://localhost:8083/api/transactions",
  onPaymentSuccess,
}) {
  const [phoneInput, setPhoneInput] = useState("");
  const [amountInput, setAmountInput] = useState("");
  const [paymentLoading, setPaymentLoading] = useState(false);
  const [paymentError, setPaymentError] = useState("");

  if (!show) return null;

  const resetAndClose = () => {
    setPhoneInput("");
    setAmountInput("");
    setPaymentError("");
    onClose();
  };

  const handleClose = () => {
    if (paymentLoading) return;
    resetAndClose();
  };

  const handleCashPayment = async (e) => {
    e.preventDefault();
    setPaymentError("");

    const cleanPhone = phoneInput.trim();
    const numAmount = Number(amountInput);

    if (!cleanPhone || !numAmount || numAmount <= 0) {
      setPaymentError(
        "Veuillez saisir un numéro de téléphone et un montant valide."
      );
      return;
    }

    setPaymentLoading(true);

    try {
      const custRes = await fetch(customersUrl);
      if (!custRes.ok) {
        throw new Error("Impossible de charger la liste des clients.");
      }
      const custData = await custRes.json();
      const custList = Array.isArray(custData)
        ? custData
        : custData.customers || custData.content || custData.data || [];

      const matchedCustomer = custList.find((c) => {
        const cPhone = String(c.phone || c.phoneNumber || "").trim();
        return cPhone && cPhone === cleanPhone;
      });

      if (!matchedCustomer) {
        throw new Error("Aucun client trouvé avec ce numéro de téléphone.");
      }

      const accRes = await fetch(
        `${accountsUrl}/customer/${matchedCustomer.id}`
      );
      if (!accRes.ok) {
        throw new Error("Impossible de récupérer le compte du client.");
      }
      const accounts = await accRes.json();
      const listAccounts = Array.isArray(accounts) ? accounts : [];

      if (listAccounts.length === 0) {
        throw new Error("Ce client ne possède aucun compte.");
      }

      const targetAccount =
        listAccounts.find((acc) => acc.status === "ACTIVE") || listAccounts[0];

      if (targetAccount.status !== "ACTIVE") {
        throw new Error(
          `Le compte ${targetAccount.accountNumber} n'est pas actif (${targetAccount.status}).`
        );
      }

      const patchRes = await fetch(
        `${accountsUrl}/${encodeURIComponent(
          targetAccount.accountNumber
        )}/balance`,
        {
          method: "PATCH",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            amount: numAmount,
            operation: "DEPOT",
          }),
        }
      );

      if (!patchRes.ok) {
        const errData = await patchRes.json().catch(() => ({}));
        throw new Error(
          errData.message || `Échec de l'opération (HTTP ${patchRes.status}).`
        );
      }

      const updatedAccount = await patchRes.json();
      const currency =
        updatedAccount.currency || targetAccount.currency || "TND";
      const customerFullName = [
        matchedCustomer.firstName,
        matchedCustomer.lastName,
      ]
        .filter(Boolean)
        .join(" ")
        .trim();

      const txReference = `TRX-${Date.now().toString(36).slice(-8)}`;
      const createdAt = new Date().toISOString();

      if (transactionsUrl) {
        try {
          await fetch(transactionsUrl, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
              transactionReference: txReference,
              type: "DEPOT",
              operation: "DEPOT",
              amount: numAmount,
              currency,
              status: "COMPLETED",
              accountNumber: updatedAccount.accountNumber,
              sourceAccount: updatedAccount.accountNumber,
              recipientAccountNumber: "admin",
              destinationAccount: "admin",
              customerId: matchedCustomer.id,
              customerName: customerFullName,
              createdAt,
            }),
          });
        } catch {
          // Nkammlou 3adi ken l-backend yssajjel wahdou fi PATCH /balance
        }
      }

      if (onPaymentSuccess) {
        onPaymentSuccess({
          transactionReference: txReference,
          reference: txReference,
          type: "DEPOT",
          operation: "DEPOT",
          status: "Terminé",
          customer: matchedCustomer,
          customerName: customerFullName,
          account: updatedAccount,
          accountNumber: updatedAccount.accountNumber,
          sourceAccount: updatedAccount.accountNumber,
          destinationAccount: "admin",
          recipientAccountNumber: "admin",
          amount: numAmount,
          currency,
          createdAt,
        });
      }

      resetAndClose();
    } catch (err) {
      setPaymentError(err.message || "Erreur lors du paiement.");
    } finally {
      setPaymentLoading(false);
    }
  };

  return (
    <div
      onClick={handleClose}
      style={{
        position: "fixed",
        inset: 0,
        background: "rgba(15, 23, 42, 0.55)",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        padding: "16px",
        zIndex: 110,
      }}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        style={{
          background: "#ffffff",
          borderRadius: "12px",
          padding: "24px",
          width: "100%",
          maxWidth: "450px",
          boxShadow: "0 20px 45px rgba(0, 0, 0, 0.22)",
        }}
      >
        <div
          style={{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
            marginBottom: "14px",
          }}
        >
          <h3 style={{ margin: 0 }}>Paiement / Dépôt client</h3>
          <button
            type="button"
            onClick={handleClose}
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

        <form onSubmit={handleCashPayment}>
          <div style={{ marginBottom: "12px" }}>
            <label
              style={{
                display: "block",
                marginBottom: "4px",
                fontWeight: 600,
              }}
            >
              Numéro de téléphone
            </label>
            <input
              type="text"
              placeholder="Ex: 12345678"
              value={phoneInput}
              onChange={(e) => setPhoneInput(e.target.value)}
              required
              style={{
                width: "100%",
                padding: "8px 10px",
                borderRadius: "6px",
                border: "1px solid #cbd5e1",
                boxSizing: "border-box",
              }}
            />
          </div>

          <div style={{ marginBottom: "16px" }}>
            <label
              style={{
                display: "block",
                marginBottom: "4px",
                fontWeight: 600,
              }}
            >
              Montant (TND)
            </label>
            <input
              type="number"
              step="0.01"
              min="0.01"
              placeholder="Ex: 100.00"
              value={amountInput}
              onChange={(e) => setAmountInput(e.target.value)}
              required
              style={{
                width: "100%",
                padding: "8px 10px",
                borderRadius: "6px",
                border: "1px solid #cbd5e1",
                boxSizing: "border-box",
              }}
            />
          </div>

          {paymentError && (
            <p
              style={{
                color: "#991b1b",
                fontSize: "13px",
                marginBottom: "12px",
              }}
            >
              {paymentError}
            </p>
          )}

          <div
            style={{
              display: "flex",
              justifyContent: "flex-end",
              gap: "10px",
            }}
          >
            <button
              type="button"
              onClick={handleClose}
              disabled={paymentLoading}
              style={{
                padding: "8px 14px",
                borderRadius: "6px",
                border: "1px solid #cbd5e1",
                background: "#f8fafc",
                cursor: "pointer",
              }}
            >
              Annuler
            </button>
            <button
              type="submit"
              disabled={paymentLoading}
              style={{
                padding: "8px 16px",
                borderRadius: "6px",
                border: "none",
                background: "#16a34a",
                color: "#ffffff",
                fontWeight: 600,
                cursor: "pointer",
              }}
            >
              {paymentLoading ? "Validation..." : "Valider le paiement"}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}