export type OrganizationRole = "OWNER" | "ADMIN" | "BILLING" | "DEVELOPER" | "READ_ONLY";

export type VerificationStatus = "PENDING" | "IN_REVIEW" | "VERIFIED" | "SUSPENDED";

export interface BusinessOrganization {
  id: string;
  name: string;
  verificationStatus: VerificationStatus;
  balanceMinorUnits: number;
  currency: string;
  spendCapMinorUnits: number;
  twoFactorEnforced: boolean;
}

export interface BusinessJob {
  id: string;
  organizationId: string;
  name: string;
  useCase: "MARKET_RESEARCH" | "PRICE_COMPARISON" | "AD_VERIFICATION" | "PUBLIC_DATA" | "REGIONAL_QA";
  allowedDomains: string[];
  allowedMethods: string[];
  status: "DRAFT" | "ACTIVE" | "PAUSED" | "STOPPED" | "BLOCKED";
  rateLimitRps: number;
  concurrencyLimit: number;
  dataCapMb: number;
  spendCapMinorUnits: number;
  estimatedBytes: number;
  settledBytes: number;
  createdBy: string;
  createdAt: string;
}

export interface ApiKeySummary {
  id: string;
  name: string;
  prefix: string;
  scopes: string[];
  ipAllowlist: string[];
  rateLimitPerMin: number;
  expiresAt: string | null;
  lastUsedAt: string | null;
  revoked: boolean;
}

const API_BASE_URL = process.env.NEXT_PUBLIC_BANDWIDTHHUB_API_URL || "http://localhost:4000";

export async function apiFetch<T>(path: string, options: RequestInit = {}): Promise<T> {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    headers: {
      "content-type": "application/json",
      ...(options.headers || {}),
    },
    cache: "no-store",
  });
  const payload = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(payload?.error || `Request failed with status ${response.status}`);
  }
  return payload as T;
}

export function formatCurrencyMinor(minorUnits: number, currency = "USD"): string {
  const whole = Math.trunc(minorUnits / 100);
  const cents = Math.abs(minorUnits % 100);
  return `${currency === "USD" ? "$" : `${currency} `}${whole}.${String(cents).padStart(2, "0")}`;
}

export function formatBytesHuman(bytes: number): string {
  if (bytes <= 0) return "0 B";
  const units = ["B", "KB", "MB", "GB", "TB"];
  let value = bytes;
  let idx = 0;
  while (value >= 1024 && idx < units.length - 1) {
    value /= 1024;
    idx += 1;
  }
  return `${value.toFixed(idx === 0 ? 0 : 2)} ${units[idx]}`;
}
