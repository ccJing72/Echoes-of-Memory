"use client";

import { FormEvent, useMemo, useState } from "react";

import { submitShareReport } from "../../../../lib/api-client";

type ReportFormProps = {
  token: string;
};

type SubmitState =
  | { type: "idle" }
  | { type: "submitting" }
  | { type: "success"; message: string }
  | { type: "error"; message: string };

function getVisitorDeviceId(): string {
  if (typeof window === "undefined") {
    return "server";
  }

  const key = "suiyi_report_visitor_id";
  const existing = window.localStorage.getItem(key);
  if (existing) {
    return existing;
  }

  const created = typeof crypto !== "undefined" && "randomUUID" in crypto
    ? crypto.randomUUID()
    : `visitor-${Date.now()}`;
  window.localStorage.setItem(key, created);
  return created;
}

export function ReportForm({ token }: ReportFormProps) {
  const visitorDeviceId = useMemo(() => getVisitorDeviceId(), []);
  const [state, setState] = useState<SubmitState>({ type: "idle" });

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const formData = new FormData(event.currentTarget);

    setState({ type: "submitting" });

    try {
      await submitShareReport(token, {
        reason: String(formData.get("reason") || ""),
        description: String(formData.get("description") || ""),
        contact: String(formData.get("contact") || ""),
        visitorDeviceId,
      });
      setState({ type: "success", message: "已收到反馈，我们会尽快处理。" });
      event.currentTarget.reset();
    } catch (error) {
      const message = error instanceof Error ? error.message : "提交失败，请稍后再试。";
      setState({ type: "error", message });
    }
  }

  return (
    <form className="form" onSubmit={handleSubmit}>
      <div className="field">
        <label htmlFor="reason">举报原因</label>
        <select id="reason" name="reason" required>
          <option value="privacy">泄露隐私</option>
          <option value="harassment">骚扰或辱骂</option>
          <option value="illegal">违法违规</option>
          <option value="spam">垃圾内容</option>
          <option value="other">其他</option>
        </select>
      </div>
      <div className="field">
        <label htmlFor="description">补充说明</label>
        <textarea id="description" name="description" rows={5} maxLength={500} />
      </div>
      <div className="field">
        <label htmlFor="contact">联系方式</label>
        <input id="contact" name="contact" type="text" maxLength={120} placeholder="邮箱或手机号" />
      </div>
      <button className="button" type="submit" disabled={state.type === "submitting"}>
        {state.type === "submitting" ? "提交中" : "提交举报"}
      </button>
      {state.type === "success" && <p className="subtitle">{state.message}</p>}
      {state.type === "error" && <p className="subtitle danger">{state.message}</p>}
    </form>
  );
}
