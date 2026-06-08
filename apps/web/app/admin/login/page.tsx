export default function AdminLoginPage() {
  return (
    <main className="page">
      <section className="shell">
        <div className="topbar">
          <span className="brand">随忆管理后台</span>
          <span>独立鉴权</span>
        </div>
        <div className="panel">
          <h1 className="title">管理员登录</h1>
          <p className="subtitle">后台账号与用户端账号完全隔离，敏感操作需要写入审计日志。</p>
          <form className="form">
            <div className="field">
              <label htmlFor="username">账号</label>
              <input id="username" name="username" autoComplete="username" />
            </div>
            <div className="field">
              <label htmlFor="password">密码</label>
              <input id="password" name="password" type="password" autoComplete="current-password" />
            </div>
            <div className="field">
              <label htmlFor="mfaCode">MFA 验证码</label>
              <input id="mfaCode" name="mfaCode" inputMode="numeric" />
            </div>
            <button className="button" type="submit">登录</button>
          </form>
        </div>
      </section>
    </main>
  );
}
