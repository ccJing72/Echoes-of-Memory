import { describe, expect, it } from "vitest";

import AdminLoginPage from "../app/admin/login/page";
import InactiveSharePage from "../app/share/[token]/inactive/page";
import SharePage from "../app/share/[token]/page";
import ReportSharePage from "../app/share/[token]/report/page";

describe("Next.js App Router 路由骨架", () => {
  it("公开分享页、失效页、举报页和后台登录入口均导出页面组件", () => {
    expect(typeof SharePage).toBe("function");
    expect(typeof InactiveSharePage).toBe("function");
    expect(typeof ReportSharePage).toBe("function");
    expect(typeof AdminLoginPage).toBe("function");
  });
});
