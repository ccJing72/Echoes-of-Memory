import "./globals.css";

export const metadata = {
  title: "随忆",
  description: "把日常小事整理成可以保存和分享的图文回忆"
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="zh-CN">
      <body>{children}</body>
    </html>
  );
}
