import Link from "next/link";

export default function WebHomePage() {
  return (
    <main className="page">
      <section className="shell">
        <div className="topbar">
          <span className="brand">随忆</span>
          <Link href="/admin/login">后台入口</Link>
        </div>
        <div className="panel">
          <h1 className="title">公开分享页服务已就绪</h1>
          <p className="subtitle">这里承载回忆公开访问、失效提示、投诉举报和后台入口。</p>
          <div className="actions">
            <Link className="button" href="/share/demo-token">查看分享页示例</Link>
            <Link className="button secondary" href="/share/demo-token/inactive">查看失效页</Link>
          </div>
        </div>
      </section>
    </main>
  );
}
