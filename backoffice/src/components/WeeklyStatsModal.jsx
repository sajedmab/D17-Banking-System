import { useMemo, useState } from "react";

const DAY_LABELS = ["Dim", "Lun", "Mar", "Mer", "Jeu", "Ven", "Sam"];

function toLocalDayKey(dateInput) {
  const d = new Date(dateInput);
  if (Number.isNaN(d.getTime())) return null;
  const year = d.getFullYear();
  const month = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

export default function WeeklyStatsModal({
  show,
  onClose,
  loadingStats,
  customers = [],
  customerAccountsMap = {},
  selectedCustomerId,
  setSelectedCustomerId,
  allTransactions = [],
}) {
  const [includeAllDates, setIncludeAllDates] = useState(false);

  const scopedIdentifiers = useMemo(() => {
    if (selectedCustomerId === "ALL") {
      return null;
    }

    const accountNumbers = new Set();
    const phones = new Set();

    const custObj = customers.find(
      (c) => String(c.id) === String(selectedCustomerId)
    );
    if (custObj?.phone) {
      phones.add(String(custObj.phone).trim());
    }

    const accs = customerAccountsMap[String(selectedCustomerId)] || [];
    for (const acc of accs) {
      if (acc.accountNumber) {
        accountNumbers.add(String(acc.accountNumber).trim());
      }
    }

    return { accountNumbers, phones, customerObj: custObj };
  }, [selectedCustomerId, customers, customerAccountsMap]);

  const weeklySeries = useMemo(() => {
    const now = new Date();
    const days = [];

    for (let i = 6; i >= 0; i--) {
      const d = new Date(now);
      d.setHours(0, 0, 0, 0);
      d.setDate(now.getDate() - i);

      const year = d.getFullYear();
      const month = String(d.getMonth() + 1).padStart(2, "0");
      const day = String(d.getDate()).padStart(2, "0");
      const key = `${year}-${month}-${day}`;

      days.push({
        key,
        label: DAY_LABELS[d.getDay()],
        shortDate: `${day}/${month}`,
        income: 0,
        expense: 0,
      });
    }

    const dayMap = Object.fromEntries(days.map((d) => [d.key, d]));
    const fallbackDayKey = days[days.length - 1]?.key;

    for (const tx of allTransactions) {
      const rawDate = tx?.createdAt || tx?.timestamp || tx?.date;
      const parsedKey = rawDate ? toLocalDayKey(rawDate) : null;

      let targetDayKey = parsedKey && dayMap[parsedKey] ? parsedKey : null;
      if (!targetDayKey && includeAllDates && fallbackDayKey) {
        targetDayKey = fallbackDayKey;
      }
      if (!targetDayKey) continue;

      const amount = Math.abs(Number(tx?.amount || 0));
      if (!Number.isFinite(amount) || amount === 0) continue;

      const type = String(
        tx?.type || tx?.operation || tx?.operationType || ""
      )
        .trim()
        .toUpperCase();

      const src = String(
        tx?.accountNumber ||
          tx?.sourceAccount ||
          tx?.senderAccount ||
          tx?.senderPhone ||
          ""
      ).trim();

      const dst = String(
        tx?.recipientAccountNumber ||
          tx?.destinationAccount ||
          tx?.receiverAccount ||
          tx?.receiverPhone ||
          ""
      ).trim();

      const isAdminDst = dst.toLowerCase() === "admin";
      const isAdminSrc = src.toLowerCase() === "admin";

      const isDepot =
        type.includes("DEPOT") ||
        type.includes("DEPOSIT") ||
        type.includes("CREDIT");

      const isWithdraw =
        type.includes("WITHDRAW") ||
        type.includes("RETRAIT") ||
        type.includes("DEBIT") ||
        type.includes("PAYMENT") ||
        type.includes("PAIEMENT");

      if (!scopedIdentifiers) {
        // في الإحصاء العام: لا يُحسب تحويل الأدمن كاستلام ("reçu")
        if (isDepot && !isAdminDst) {
          dayMap[targetDayKey].income += amount;
        } else if (isDepot && isAdminDst) {
          // إيداع عبر الأدمن: يظهر كحركة إيداع دون احتسابه استلاماً للأدمن
          dayMap[targetDayKey].income += amount;
        } else if (isWithdraw) {
          dayMap[targetDayKey].expense += amount;
        } else {
          // التحويلات (VIREMENT / TRANSFER): تُسجل كصادر/تحويل مرة واحدة ولا تُحسب "reçu" للأدمن
          if (!isAdminSrc && !isAdminDst) {
            dayMap[targetDayKey].expense += amount;
          } else if (isAdminSrc) {
            dayMap[targetDayKey].expense += amount;
          }
        }
      } else {
        const { accountNumbers, phones } = scopedIdentifiers;
        const isOutgoing =
          (src && accountNumbers.has(src)) || (src && phones.has(src));
        const isIncoming =
          (dst && accountNumbers.has(dst)) || (dst && phones.has(dst));

        if (!isOutgoing && !isIncoming) continue;

        if (isDepot) {
          if (isIncoming || isOutgoing) {
            dayMap[targetDayKey].income += amount;
          }
        } else if (isWithdraw) {
          dayMap[targetDayKey].expense += amount;
        } else {
          if (isOutgoing) dayMap[targetDayKey].expense += amount;
          if (isIncoming) dayMap[targetDayKey].income += amount;
        }
      }
    }

    return days;
  }, [allTransactions, scopedIdentifiers, includeAllDates]);

  if (!show) return null;

  const maxChartVal = Math.max(
    100,
    ...weeklySeries.map((d) => Math.max(d.income, d.expense))
  );

  const chartWidth = 460;
  const chartHeight = 230;
  const padLeft = 46;
  const padRight = 18;
  const padTop = 16;
  const padBottom = 34;
  const plotW = chartWidth - padLeft - padRight;
  const plotH = chartHeight - padTop - padBottom;

  const getX = (idx) =>
    padLeft +
    (weeklySeries.length <= 1 ? 0 : (idx / (weeklySeries.length - 1)) * plotW);

  const getY = (val) => padTop + plotH - (val / maxChartVal) * plotH;

  const incomePolyline = weeklySeries
    .map((d, i) => `${getX(i)},${getY(d.income)}`)
    .join(" ");

  const expensePolyline = weeklySeries
    .map((d, i) => `${getX(i)},${getY(d.expense)}`)
    .join(" ");

  const totalWeeklyIncome = weeklySeries.reduce((s, d) => s + d.income, 0);
  const totalWeeklyExpense = weeklySeries.reduce((s, d) => s + d.expense, 0);

  return (
    <div
      onClick={onClose}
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
          maxWidth: "860px",
          maxHeight: "90vh",
          overflowY: "auto",
          boxShadow: "0 20px 45px rgba(0, 0, 0, 0.22)",
        }}
      >
        <div
          style={{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
            marginBottom: "16px",
            gap: "12px",
            flexWrap: "wrap",
          }}
        >
          <div>
            <h3 style={{ margin: 0 }}>Statistiques hebdomadaires par client</h3>
            <p
              style={{
                margin: "4px 0 0",
                fontSize: "13px",
                color: "#64748b",
              }}
            >
              Sélectionnez un client dans la liste pour afficher ses entrées
              (vert) et paiements / sorties (rouge)
            </p>
          </div>

          <div style={{ display: "flex", alignItems: "center", gap: "12px" }}>
            <label
              style={{
                display: "flex",
                alignItems: "center",
                gap: "6px",
                fontSize: "12px",
                color: "#334155",
                cursor: "pointer",
              }}
            >
              <input
                type="checkbox"
                checked={includeAllDates}
                onChange={(e) => setIncludeAllDates(e.target.checked)}
              />
              Inclure anciennes dates
            </label>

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
        </div>

        {loadingStats ? (
          <p>Chargement des clients et des statistiques...</p>
        ) : (
          <div
            style={{
              display: "grid",
              gridTemplateColumns: "260px 1fr",
              gap: "18px",
              alignItems: "start",
            }}
          >
            <div
              style={{
                border: "1px solid #e2e8f0",
                borderRadius: "10px",
                padding: "10px",
                maxHeight: "380px",
                overflowY: "auto",
                background: "#f8fafc",
              }}
            >
              <div
                style={{
                  fontSize: "12px",
                  fontWeight: 700,
                  color: "#475569",
                  marginBottom: "8px",
                  padding: "0 4px",
                }}
              >
                Liste des clients ({customers.length})
              </div>

              <button
                type="button"
                onClick={() => setSelectedCustomerId("ALL")}
                style={{
                  width: "100%",
                  textAlign: "left",
                  padding: "9px 10px",
                  borderRadius: "8px",
                  border: "1px solid",
                  borderColor:
                    selectedCustomerId === "ALL" ? "#0f172a" : "#e2e8f0",
                  background:
                    selectedCustomerId === "ALL" ? "#0f172a" : "#ffffff",
                  color: selectedCustomerId === "ALL" ? "#ffffff" : "#0f172a",
                  fontWeight: 600,
                  fontSize: "13px",
                  cursor: "pointer",
                  marginBottom: "6px",
                }}
              >
                Tous les clients
              </button>

              {customers.map((cust) => {
                const isSelected =
                  String(selectedCustomerId) === String(cust.id);
                const fullName =
                  [cust.firstName, cust.lastName]
                    .filter(Boolean)
                    .join(" ")
                    .trim() || `Client #${cust.id}`;

                return (
                  <button
                    key={cust.id}
                    type="button"
                    onClick={() => setSelectedCustomerId(String(cust.id))}
                    style={{
                      width: "100%",
                      textAlign: "left",
                      padding: "9px 10px",
                      borderRadius: "8px",
                      border: "1px solid",
                      borderColor: isSelected ? "#0284c7" : "#e2e8f0",
                      background: isSelected ? "#e0f2fe" : "#ffffff",
                      color: "#0f172a",
                      cursor: "pointer",
                      marginBottom: "6px",
                    }}
                  >
                    <div style={{ fontWeight: 600, fontSize: "13px" }}>
                      #{cust.id} — {fullName}
                    </div>
                    <div style={{ fontSize: "11px", color: "#64748b" }}>
                      {cust.phone || "-"} • {cust.status || "ACTIVE"}
                    </div>
                  </button>
                );
              })}
            </div>

            <div>
              <div
                style={{
                  marginBottom: "10px",
                  fontSize: "14px",
                  fontWeight: 600,
                  color: "#0f172a",
                }}
              >
                {selectedCustomerId === "ALL"
                  ? "Statistiques globales (Tous les clients)"
                  : `Statistiques de : ${
                      scopedIdentifiers?.customerObj
                        ? `${scopedIdentifiers.customerObj.firstName || ""} ${
                            scopedIdentifiers.customerObj.lastName || ""
                          }`.trim()
                        : `Client #${selectedCustomerId}`
                    }`}
              </div>

              <div
                style={{
                  display: "grid",
                  gridTemplateColumns: "1fr 1fr",
                  gap: "12px",
                  marginBottom: "12px",
                }}
              >
                <div
                  style={{
                    padding: "10px 12px",
                    borderRadius: "8px",
                    background: "#ecfdf5",
                    border: "1px solid #a7f3d0",
                  }}
                >
                  <div style={{ fontSize: "12px", color: "#065f46" }}>
                    {selectedCustomerId === "ALL"
                      ? "Dépôts / Entrées (7 jours)"
                      : "Entrées (7 jours)"}
                  </div>
                  <strong style={{ fontSize: "17px", color: "#10b981" }}>
                    +{totalWeeklyIncome.toFixed(2)} TND
                  </strong>
                </div>

                <div
                  style={{
                    padding: "10px 12px",
                    borderRadius: "8px",
                    background: "#fef2f2",
                    border: "1px solid #fecaca",
                  }}
                >
                  <div style={{ fontSize: "12px", color: "#991b1b" }}>
                    {selectedCustomerId === "ALL"
                      ? "Virements / Sorties (7 jours)"
                      : "Paiements / Sorties (7 jours)"}
                  </div>
                  <strong style={{ fontSize: "17px", color: "#ef4444" }}>
                    -{totalWeeklyExpense.toFixed(2)} TND
                  </strong>
                </div>
              </div>

              <div
                style={{
                  display: "flex",
                  gap: "20px",
                  fontSize: "13px",
                  marginBottom: "8px",
                }}
              >
                <span>
                  <strong style={{ color: "#10b981" }}>●</strong> Entrées
                </span>
                <span>
                  <strong style={{ color: "#ef4444" }}>●</strong> Paiements /
                  Sorties
                </span>
              </div>

              <svg
                viewBox={`0 0 ${chartWidth} ${chartHeight}`}
                style={{ width: "100%", height: "auto", display: "block" }}
              >
                {[0, 0.25, 0.5, 0.75, 1].map((ratio, idx) => {
                  const y = padTop + plotH - ratio * plotH;
                  const val = (maxChartVal * ratio).toFixed(0);
                  return (
                    <g key={idx}>
                      <line
                        x1={padLeft}
                        y1={y}
                        x2={chartWidth - padRight}
                        y2={y}
                        stroke="#e2e8f0"
                        strokeDasharray="4 4"
                      />
                      <text
                        x={padLeft - 8}
                        y={y + 4}
                        textAnchor="end"
                        fontSize="11"
                        fill="#64748b"
                      >
                        {val}
                      </text>
                    </g>
                  );
                })}

                <polyline
                  fill="none"
                  stroke="#10b981"
                  strokeWidth="3"
                  points={incomePolyline}
                />

                <polyline
                  fill="none"
                  stroke="#ef4444"
                  strokeWidth="3"
                  points={expensePolyline}
                />

                {weeklySeries.map((d, i) => {
                  const x = getX(i);
                  const yIn = getY(d.income);
                  const yEx = getY(d.expense);
                  return (
                    <g key={d.key}>
                      <circle cx={x} cy={yIn} r="4.5" fill="#10b981" />
                      <circle cx={x} cy={yEx} r="4.5" fill="#ef4444" />
                      <text
                        x={x}
                        y={chartHeight - 13}
                        textAnchor="middle"
                        fontSize="11"
                        fontWeight="600"
                        fill="#334155"
                      >
                        {d.label}
                      </text>
                      <text
                        x={x}
                        y={chartHeight - 2}
                        textAnchor="middle"
                        fontSize="9.5"
                        fill="#94a3b8"
                      >
                        {d.shortDate}
                      </text>
                    </g>
                  );
                })}
              </svg>
            </div>
          </div>
        )}

        <div style={{ marginTop: "16px", textAlign: "right" }}>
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