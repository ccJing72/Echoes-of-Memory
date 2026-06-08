import Link from "next/link";

import { fetchInactiveShare } from "../../../../lib/api-client";

type InactiveSharePageProps = {
  params?: {
    token?: string;
  };
};

async function loadInactiveShare(token: string) {
  if (token === "demo-token") {
    return {
      reasonCode: "share.inactive",
      reasonText: "这段回忆暂时无法访问",
      downloadAppUrl: "https://example.com/download"
    };
  }

  return fetchInactiveShare(token);
}

export default async function InactiveSharePage({ params }: InactiveSharePageProps) {
  const token = params?.token || "demo-token";
  const inactive = await loadInactiveShare(token);

  return (
    <main className="page">
      <section className="shell">
        <div className="topbar">
          <span className="brand">随忆</span>
          <span>{inactive.reasonCode}</span>
        </div>
        <div className="panel">
          <h1 className="title">这段回忆暂时无法访问</h1>
          <p className="subtitle">{inactive.reasonText}</p>
          <div className="actions">
            <Link className="button" href={inactive.downloadAppUrl}>打开或下载随忆</Link>
          </div>
        </div>
      </section>
    </main>
  );
}
