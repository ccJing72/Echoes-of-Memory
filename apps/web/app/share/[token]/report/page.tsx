import { ReportForm } from "./report-form";

type ReportSharePageProps = {
  params?: {
    token?: string;
  };
};

export default function ReportSharePage({ params }: ReportSharePageProps) {
  const token = params?.token || "";

  return (
    <main className="page">
      <section className="shell">
        <div className="topbar">
          <span className="brand">随忆</span>
          <span>分享举报</span>
        </div>
        <div className="panel">
          <h1 className="title">举报这条公开回忆</h1>
          <p className="subtitle">请尽量提供准确原因，联系方式仅用于必要时沟通处理进展。</p>
          <ReportForm token={token} />
        </div>
      </section>
    </main>
  );
}
