// Formatos do JSON da API Java (os records do backend, em camelCase).

// demo: conta de demonstração (dados fictícios); o app mostra uma faixa e esconde o que não funciona nela.
// assistant: a IA está configurada no servidor; sem ela, o assistente some do app.
export type User = { id: number; name: string; email: string; telegramChatId: string | null; demo: boolean; assistant: boolean };

export type Account = {
  id: string;
  name: string;
  type: "BANK" | "CREDIT";
  subtype: string | null;
  balance: number;
  creditLimit: number | null;
  availableCredit: number | null;
  updatedAt: string;
};

export type TxRow = {
  id: string;
  date: string;
  description: string;
  merchant: string | null;
  amount: number;
  category: string | null;
  categorySource: string | null;
  accountName: string;
};

export type Subscription = {
  key: string;
  name: string;
  category: string | null;
  amount: number;
  previousAmount: number | null;
  count: number;
  firstDate: string;
  lastDate: string;
  nextDate: string;
  active: boolean;
};

export type Alert = { id: number; kind: string; title: string; body: string; read: boolean; createdAt: string };

export type Item = { id: string; label: string | null; lastSyncAt: string | null; lastError: string | null };

export type MonthTotals = { spent: number; income: number };

export type Overview = {
  month: string;
  currentMonth: boolean;
  hasAccounts: boolean;
  cash: number;
  cardBill: number;
  totals: MonthTotals;
  previousTotals: MonthTotals;
  spentChangePercent: number | null;
  categories: { category: string; total: number; count: number }[];
  lastMonths: { month: string; spent: number; income: number }[];
  recentTransactions: TxRow[];
  upcomingSubscriptions: Subscription[];
  latestAlerts: Alert[];
};

export type SyncReport = {
  items: number;
  accounts: number;
  transactions: number;
  categorized: number;
  newAlerts: number;
  errors: string[];
};
