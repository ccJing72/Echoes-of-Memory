const DEFAULT_API_BASE_URL = "http://localhost:8080";

type ApiEnvelope<T> = {
  success: boolean;
  data?: T;
  error?: {
    code: string;
    message: string;
    details?: unknown;
  };
};

export type PublicShare = {
  status: "active";
  memoryTitle: string;
  content: string;
  timeline: Array<{ timeLabel?: string; text: string }>;
  publicFiles: Array<{ fileId: string; url: string; alt?: string }>;
  nickname: string;
  generatedAt: string;
  downloadAppUrl: string;
};

export type InactiveShare = {
  reasonCode: string;
  reasonText: string;
  downloadAppUrl: string;
};

export type ShareReportInput = {
  reason: string;
  description: string;
  contact: string;
  visitorDeviceId: string;
};

export type ShareReportResult = {
  reportId: string;
  status: string;
  createdAt: string;
};

type FetchLike = typeof fetch;

function getApiBaseUrl(): string {
  return (process.env.SUIYI_API_BASE_URL || process.env.NEXT_PUBLIC_SUIYI_API_BASE_URL || DEFAULT_API_BASE_URL).replace(/\/$/, "");
}

function createIdempotencyKey(): string {
  if (typeof crypto !== "undefined" && "randomUUID" in crypto) {
    return `web-report-${crypto.randomUUID()}`;
  }

  return `web-report-${Date.now()}`;
}

async function parseApiResponse<T>(response: Response): Promise<T> {
  const body = (await response.json()) as ApiEnvelope<T>;

  if (!response.ok || !body.success || !body.data) {
    throw new Error(body.error?.message || "请求失败");
  }

  return body.data;
}

export async function fetchPublicShare(token: string, fetcher: FetchLike = fetch): Promise<PublicShare> {
  const response = await fetcher(`${getApiBaseUrl()}/api/v1/web/shares/${encodeURIComponent(token)}`, {
    method: "GET",
    headers: {
      Accept: "application/json"
    },
    cache: "no-store"
  });

  return parseApiResponse<PublicShare>(response as Response);
}

export async function fetchInactiveShare(token: string, fetcher: FetchLike = fetch): Promise<InactiveShare> {
  const response = await fetcher(`${getApiBaseUrl()}/api/v1/web/shares/${encodeURIComponent(token)}/inactive`, {
    method: "GET",
    headers: {
      Accept: "application/json"
    },
    cache: "no-store"
  });

  return parseApiResponse<InactiveShare>(response as Response);
}

export async function submitShareReport(
  token: string,
  input: ShareReportInput,
  fetcher: FetchLike = fetch
): Promise<ShareReportResult> {
  const response = await fetcher(`${getApiBaseUrl()}/api/v1/web/shares/${encodeURIComponent(token)}/reports`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "Idempotency-Key": createIdempotencyKey()
    },
    body: JSON.stringify(input)
  });

  return parseApiResponse<ShareReportResult>(response as Response);
}
