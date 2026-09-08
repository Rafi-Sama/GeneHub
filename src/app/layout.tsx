import type { Metadata } from "next";
import "./globals.css";
import { ErrorBoundary } from "@/components/error/error-boundary";

export const metadata: Metadata = {
  title: "GeneHub | Precision Genomics Intelligence",
  description:
    "GeneHub is a precision genomics platform for DNA analysis, AI-guided interpretation, visualization, collaboration, and privacy-first clinical decision support.",
  icons: {
    icon: "/dna-icon.svg",
  },
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="en">
      <body>
        <ErrorBoundary>{children}</ErrorBoundary>
      </body>
    </html>
  );
}
