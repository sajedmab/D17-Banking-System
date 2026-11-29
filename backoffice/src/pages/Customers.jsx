import { useEffect, useState } from "react";
import { adminApi } from "../services/api";

const CUSTOMER_API_URL = "http://localhost:8081/api/customers";

export default function Customers() {
  const [customers, setCustomers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const [selectedCustomer, setSelectedCustomer] = useState(null);
  const [formData, setFormData] = useState({
    firstName: "",
    lastName: "",
    phone: "",
    email: "",
    status: "ACTIVE",
  });
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState("");
  const [saveSuccess, setSaveSuccess] = useState("");

  const fetchCustomers = () => {
    setLoading(true);
    setError("");
    adminApi
      .getCustomers()
      .then((res) => {
        const list = Array.isArray(res)
          ? res
          : res.customers || res.content || res.data || [];
        setCustomers(list);
      })
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    fetchCustomers();
  }, []);

  const getFullName = (customer) =>
    [customer.firstName, customer.lastName].filter(Boolean).join(" ").trim() ||
    customer.name ||
    "-";

  const isActiveStatus = (customer) =>
    customer.status === "ACTIVE" ||
    customer.status === "Active" ||
    customer.enabled === true;

  const openCustomerModal = (customer) => {
    setSelectedCustomer(customer);
    setSaveError("");
    setSaveSuccess("");
    setFormData({
      firstName: customer.firstName || "",
      lastName: customer.lastName || "",
      phone: customer.phone || "",
      email: customer.email || "",
      status: isActiveStatus(customer) ? "ACTIVE" : "BLOCKED",
    });
  };

  const closeModal = () => {
    if (saving) return;
    setSelectedCustomer(null);
    setSaveError("");
    setSaveSuccess("");
  };

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
  };

  const handleSave = async (e) => {
    e.preventDefault();
    if (!selectedCustomer) return;

    setSaving(true);
    setSaveError("");
    setSaveSuccess("");

    const id = selectedCustomer.id;
    const payload = {
      ...selectedCustomer,
      firstName: formData.firstName.trim(),
      lastName: formData.lastName.trim(),
      phone: formData.phone.trim(),
      email: formData.email.trim(),
      status: formData.status,
    };

    try {
      let updated = null;

      if (typeof adminApi.updateCustomer === "function") {
        updated = await adminApi.updateCustomer(id, payload);
      } else {
        let res = await fetch(`${CUSTOMER_API_URL}/${id}`, {
          method: "PUT",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(payload),
        });

        if (res.status === 405) {
          res = await fetch(`${CUSTOMER_API_URL}/${id}`, {
            method: "PATCH",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload),
          });
        }

        if (!res.ok) {
          const text = await res.text();
          throw new Error(text || `Erreur HTTP ${res.status}`);
        }

        const contentType = res.headers.get("content-type") || "";
        updated = contentType.includes("application/json")
          ? await res.json()
          : payload;
      }

      const finalCustomer =
        updated && typeof updated === "object" && !Array.isArray(updated)
          ? { ...payload, ...updated }
          : payload;

      setCustomers((prev) =>
        prev.map((item) => (item.id === id ? finalCustomer : item))
      );
      setSelectedCustomer(finalCustomer);
      setSaveSuccess("Modifications enregistrées dans la base de données avec succès.");
    } catch (err) {
      setSaveError(err.message || "Impossible d'enregistrer les modifications.");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div>
      <h2 style={{ marginBottom: "20px" }}>Gestion des clients</h2>
      {error && <p style={{ color: "#991b1b", marginBottom: "12px" }}>{error}</p>}

      {loading ? (
        <p>Chargement des clients...</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>ID</th>
              <th>Nom complet</th>
              <th>Téléphone</th>
              <th>E-mail</th>
              <th>Statut</th>
            </tr>
          </thead>
          <tbody>
            {customers.map((customer) => {
              const fullName = getFullName(customer);
              const isActive = isActiveStatus(customer);

              return (
                <tr
                  key={customer.id}
                  onClick={() => openCustomerModal(customer)}
                  style={{ cursor: "pointer" }}
                  title="Cliquer pour afficher et modifier les informations du client"
                >
                  <td>{customer.id}</td>
                  <td>{fullName}</td>
                  <td>{customer.phone || "-"}</td>
                  <td>{customer.email || "-"}</td>
                  <td>
                    <span
                      className={`badge ${isActive ? "badge-success" : "badge-danger"}`}
                    >
                      {isActive ? "Actif" : "Bloqué"}
                    </span>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      )}

      {selectedCustomer && (
        <div
          onClick={closeModal}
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
              maxWidth: "480px",
              maxHeight: "88vh",
              overflowY: "auto",
              boxShadow: "0 20px 40px rgba(0, 0, 0, 0.2)",
            }}
          >
            <div
              style={{
                display: "flex",
                justifyContent: "space-between",
                alignItems: "center",
                marginBottom: "12px",
              }}
            >
              <h3 style={{ margin: 0 }}>
                Modifier le client #{selectedCustomer.id}
              </h3>
              <button
                type="button"
                onClick={closeModal}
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

            {selectedCustomer.demoCustomerCode && (
              <p style={{ fontSize: "13px", color: "#475569", marginTop: 0 }}>
                <strong>Code client :</strong> {selectedCustomer.demoCustomerCode}
              </p>
            )}

            <form onSubmit={handleSave}>
              <div style={{ marginBottom: "12px" }}>
                <label
                  style={{ display: "block", marginBottom: "4px", fontWeight: 600 }}
                >
                  Prénom
                </label>
                <input
                  type="text"
                  name="firstName"
                  value={formData.firstName}
                  onChange={handleChange}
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

              <div style={{ marginBottom: "12px" }}>
                <label
                  style={{ display: "block", marginBottom: "4px", fontWeight: 600 }}
                >
                  Nom
                </label>
                <input
                  type="text"
                  name="lastName"
                  value={formData.lastName}
                  onChange={handleChange}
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

              <div style={{ marginBottom: "12px" }}>
                <label
                  style={{ display: "block", marginBottom: "4px", fontWeight: 600 }}
                >
                  Téléphone
                </label>
                <input
                  type="text"
                  name="phone"
                  value={formData.phone}
                  onChange={handleChange}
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

              <div style={{ marginBottom: "12px" }}>
                <label
                  style={{ display: "block", marginBottom: "4px", fontWeight: 600 }}
                >
                  E-mail
                </label>
                <input
                  type="email"
                  name="email"
                  value={formData.email}
                  onChange={handleChange}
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
                  style={{ display: "block", marginBottom: "4px", fontWeight: 600 }}
                >
                  Statut
                </label>
                <select
                  name="status"
                  value={formData.status}
                  onChange={handleChange}
                  style={{
                    width: "100%",
                    padding: "8px 10px",
                    borderRadius: "6px",
                    border: "1px solid #cbd5e1",
                    boxSizing: "border-box",
                    background: "#fff",
                  }}
                >
                  <option value="ACTIVE">Actif (ACTIVE)</option>
                  <option value="BLOCKED">Bloqué (BLOCKED)</option>
                </select>
              </div>

              {saveError && (
                <p
                  style={{
                    color: "#991b1b",
                    marginBottom: "12px",
                    fontSize: "13px",
                  }}
                >
                  {saveError}
                </p>
              )}

              {saveSuccess && (
                <p
                  style={{
                    color: "#166534",
                    marginBottom: "12px",
                    fontSize: "13px",
                  }}
                >
                  {saveSuccess}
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
                  onClick={closeModal}
                  disabled={saving}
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
                  disabled={saving}
                  style={{
                    padding: "8px 16px",
                    borderRadius: "6px",
                    border: "none",
                    background: "#0284c7",
                    color: "#ffffff",
                    fontWeight: 600,
                    cursor: "pointer",
                  }}
                >
                  {saving ? "Enregistrement..." : "Enregistrer"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}