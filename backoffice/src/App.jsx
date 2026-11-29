import { useState, useCallback, useEffect } from "react";
import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom";
import MainLayout from "./layouts/MainLayout";
import Login from "./pages/Login";
import Dashboard from "./pages/Dashboard";
import Transactions from "./pages/Transactions";
import Customers from "./pages/Customers";
import { getToken } from "./services/api";

export default function App() {
  const [liveTransactions, setLiveTransactions] = useState([]);
  const [isAuthenticated, setIsAuthenticated] = useState(() =>
    Boolean(getToken())
  );

  useEffect(() => {
    const onUnauthorized = () => {
      setIsAuthenticated(false);
    };
    window.addEventListener("admin:unauthorized", onUnauthorized);
    return () => window.removeEventListener("admin:unauthorized", onUnauthorized);
  }, []);

  const handleNewTransfer = useCallback((newTx = {}) => {
    const txRef =
      newTx.transactionReference ||
      newTx.reference ||
      `TRX-${Date.now()}`;

    const sourceAcc =
      newTx.accountNumber ||
      newTx.sourceAccount ||
      newTx.from ||
      newTx.senderPhone ||
      "-";

    const destAcc =
      newTx.recipientAccountNumber ||
      newTx.destinationAccount ||
      newTx.to ||
      newTx.receiverPhone ||
      "-";

    const normalizedTx = {
      ...newTx,
      id: newTx.id ?? txRef,
      reference: txRef,
      transactionReference: txRef,
      from: sourceAcc,
      sourceAccount: sourceAcc,
      accountNumber: newTx.accountNumber || sourceAcc,
      to: destAcc,
      destinationAccount: destAcc,
      recipientAccountNumber: newTx.recipientAccountNumber || destAcc,
      amount: newTx.amount ?? 0,
      currency: newTx.currency || "TND",
      status: newTx.status || "Terminé",
      createdAt: newTx.createdAt || new Date().toISOString(),
    };

    setLiveTransactions((prev) => {
      const exists = prev.some(
        (item) =>
          (normalizedTx.id != null && item.id === normalizedTx.id) ||
          (item.transactionReference &&
            item.transactionReference === normalizedTx.transactionReference)
      );
      return exists ? prev : [normalizedTx, ...prev];
    });
  }, []);

  return (
    <BrowserRouter>
      <Routes>
        <Route
          path="/login"
          element={
            isAuthenticated ? (
              <Navigate to="/" replace />
            ) : (
              <Login onLoginSuccess={() => setIsAuthenticated(true)} />
            )
          }
        />

        <Route
          path="/"
          element={
            isAuthenticated ? (
              <MainLayout
                onNewTransfer={handleNewTransfer}
                onLogout={() => setIsAuthenticated(false)}
              />
            ) : (
              <Navigate to="/login" replace />
            )
          }
        >
          <Route
            index
            element={<Dashboard transactions={liveTransactions} />}
          />
          <Route
            path="transactions"
            element={<Transactions liveTransactions={liveTransactions} />}
          />
          <Route path="customers" element={<Customers />} />
        </Route>

        <Route
          path="*"
          element={
            <Navigate to={isAuthenticated ? "/" : "/login"} replace />
          }
        />
      </Routes>
    </BrowserRouter>
  );
}