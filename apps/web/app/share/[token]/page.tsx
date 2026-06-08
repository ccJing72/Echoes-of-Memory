import Link from "next/link";

import { fetchPublicShare } from "../../../lib/api-client";

type SharePageProps = {
  params?: {
    token?: string;
  };
};

const demoShare = {
  status: "active" as const,
  memoryTitle: "一段被晚风记住的日子",
  content: "这一天从一些很小的事情里慢慢亮起来。你记录下散步、花和傍晚的风，也给后来回头看的自己留了一点柔软。",
  timeline: [
    { timeLabel: "傍晚", text: "和朋友散步，风很舒服。" },
    { timeLabel: "晚上", text: "回家路上买了一束花。" }
  ],
  publicFiles: [],
  nickname: "随忆用户",
  generatedAt: "2026-06-04T12:00:00+08:00",
  downloadAppUrl: "https://example.com/download"
};

async function loadShare(token: string) {
  if (token === "demo-token") {
    return demoShare;
  }

  return fetchPublicShare(token);
}

export default async function SharePage({ params }: SharePageProps) {
  const token = params?.token || "demo-token";
  const share = await loadShare(token);

  return (
    <main className="page">
      <article className="shell">
        <div className="topbar">
          <span className="brand">随忆</span>
          <span>{share.nickname}</span>
        </div>
        <section className="panel">
          <h1 className="title">{share.memoryTitle}</h1>
          <p className="subtitle">生成时间：{share.generatedAt}</p>

          {share.publicFiles.length > 0 && (
            <div className="photo-grid">
              {share.publicFiles.map((file) => (
                <img key={file.fileId} src={file.url} alt={file.alt || "公开回忆照片"} />
              ))}
            </div>
          )}

          <div className="content">{share.content}</div>

          {share.timeline.length > 0 && (
            <div className="timeline">
              {share.timeline.map((item, index) => (
                <div className="timeline-item" key={`${item.timeLabel}-${index}`}>
                  <strong>{item.timeLabel || "片段"}</strong>
                  <div>{item.text}</div>
                </div>
              ))}
            </div>
          )}

          <div className="actions">
            <Link className="button" href={share.downloadAppUrl}>打开或下载随忆</Link>
            <Link className="button secondary" href={`/share/${encodeURIComponent(token)}/report`}>举报</Link>
          </div>
        </section>
      </article>
    </main>
  );
}
