import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { Lock, Mail } from "lucide-react";

const ADMIN_EMAIL = "admin@admin.com";
const ADMIN_PASSWORD = "123456";

export default function Login({ onLoginSuccess }) {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const navigate = useNavigate();

  const handleSubmit = (e) => {
    e.preventDefault();
    setError("");

    if (email.trim() === ADMIN_EMAIL && password === ADMIN_PASSWORD) {
      localStorage.setItem("isAdminAuthenticated", "true");
      localStorage.setItem("adminEmail", ADMIN_EMAIL);
      if (onLoginSuccess) onLoginSuccess();
      navigate("/", { replace: true });
    } else {
      setError("Adresse e-mail ou mot de passe incorrect.");
    }
  };

  return (
    <div
      style={{
        minHeight: "100vh",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        backgroundColor: "#0f172a",
        padding: "20px",
      }}
    >
      <div
        className="card"
        style={{
          width: "100%",
          maxWidth: "400px",
          padding: "30px",
          borderRadius: "12px",
        }}
      >
        <h2 style={{ marginBottom: "8px", color: "#0f172a" }}>Connexion Admin</h2>
        <p style={{ marginBottom: "22px", color: "#64748b", fontSize: "14px" }}>
          backoffice Admin D17 — Accès réservé à l'administration
        </p>

        {error && (
          <div
            style={{
              backgroundColor: "#fee2e2",
              color: "#991b1b",
              padding: "10px 12px",
              borderRadius: "8px",
              marginBottom: "15px",
              fontSize: "13px",
              fontWeight: "600",
            }}
          >
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit}>
          <div style={{ marginBottom: "15px" }}>
            <label
              style={{
                display: "flex",
                alignItems: "center",
                gap: "6px",
                marginBottom: "6px",
                fontSize: "14px",
                fontWeight: "600",
              }}
            >
              <Mail size={16} /> Adresse e-mail
            </label>
            <input
              type="email"
              required
              placeholder="example@gmail.com"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              style={{
                width: "100%",
                padding: "10px 12px",
                borderRadius: "8px",
                border: "1px solid #cbd5e1",
                fontSize: "14px",
              }}
            />
          </div>

          <div style={{ marginBottom: "20px" }}>
            <label
              style={{
                display: "flex",
                alignItems: "center",
                gap: "6px",
                marginBottom: "6px",
                fontSize: "14px",
                fontWeight: "600",
              }}
            >
              <Lock size={16} /> Mot de passe
            </label>
            <input
              type="password"
              required
              placeholder="••••••••"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              style={{
                width: "100%",
                padding: "10px 12px",
                borderRadius: "8px",
                border: "1px solid #cbd5e1",
                fontSize: "14px",
              }}
            />
          </div>

          <button
            type="submit"
            className="btn btn-primary"
            style={{
              width: "100%",
              padding: "11px",
              fontSize: "15px",
              fontWeight: "600",
            }}
          >
            Se connecter
          </button>
        </form>
      </div>
    </div>
  );
}