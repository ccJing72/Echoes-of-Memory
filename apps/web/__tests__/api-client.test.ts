import { describe, expect, it, vi } from "vitest";

import {
  fetchInactiveShare,
  fetchPublicShare,
  submitShareReport
} from "../lib/api-client";

describe("Web 公开分享 API client", () => {
  it("按契约请求公开分享详情", async () => {
    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          status: "active",
          memoryTitle: "夏日回忆",
          content: "那天的风很轻。",
          timeline: [],
          publicFiles: [],
          nickname: "随忆用户",
          generatedAt: "2026-06-04T12:00:00+08:00",
          downloadAppUrl: "https://example.com/download"
        }
      })
    });

    const data = await fetchPublicShare("share_token_1", fetchMock);

    expect(fetchMock).toHaveBeenCalledWith(
      "http://localhost:8080/api/v1/web/shares/share_token_1",
      expect.objectContaining({ method: "GET" })
    );
    expect(data.memoryTitle).toBe("夏日回忆");
  });

  it("按契约读取分享失效信息", async () => {
    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          reasonCode: "share.inactive",
          reasonText: "分享已失效",
          downloadAppUrl: "https://example.com/download"
        }
      })
    });

    const data = await fetchInactiveShare("share_token_2", fetchMock);

    expect(fetchMock).toHaveBeenCalledWith(
      "http://localhost:8080/api/v1/web/shares/share_token_2/inactive",
      expect.objectContaining({ method: "GET" })
    );
    expect(data.reasonText).toBe("分享已失效");
  });

  it("提交举报时携带幂等键和举报内容", async () => {
    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          reportId: "report_1",
          status: "submitted",
          createdAt: "2026-06-04T12:00:00+08:00"
        }
      })
    });

    const data = await submitShareReport(
      "share_token_3",
      {
        reason: "spam",
        description: "疑似垃圾内容",
        contact: "user@example.com",
        visitorDeviceId: "visitor_1"
      },
      fetchMock
    );

    expect(fetchMock).toHaveBeenCalledWith(
      "http://localhost:8080/api/v1/web/shares/share_token_3/reports",
      expect.objectContaining({
        method: "POST",
        headers: expect.objectContaining({
          "Idempotency-Key": expect.stringContaining("web-report-")
        }),
        body: JSON.stringify({
          reason: "spam",
          description: "疑似垃圾内容",
          contact: "user@example.com",
          visitorDeviceId: "visitor_1"
        })
      })
    );
    expect(data.status).toBe("submitted");
  });
});
