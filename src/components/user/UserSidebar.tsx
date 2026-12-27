"use client";

import { useState, useEffect } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import styles from "@/components/dashboard/Sidebar.module.css";
import Image from "next/image";

const Icons = {
  Home: <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"></path><polyline points="9 22 9 12 15 12 15 22"></polyline></svg>,
  Upload: <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path><polyline points="17 8 12 3 7 8"></polyline><line x1="12" y1="3" x2="12" y2="15"></line></svg>,
  Results: <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path><polyline points="14 2 14 8 20 8"></polyline><line x1="16" y1="13" x2="8" y2="13"></line><line x1="16" y1="17" x2="8" y2="17"></line><polyline points="10 9 9 9 8 9"></polyline></svg>,
  Reports: <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path><polyline points="14 2 14 8 20 8"></polyline><line x1="16" y1="13" x2="8" y2="13"></line><line x1="16" y1="17" x2="8" y2="17"></line><polyline points="10 9 9 9 8 9"></polyline></svg>,
  Specialists: <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M22 12h-4l-3 9L9 3l-3 9H2"></path></svg>,
  ChevronDown: <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><polyline points="6 9 12 15 18 9"></polyline></svg>,
  ChevronLeft: <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><polyline points="15 18 9 12 15 6"></polyline></svg>,
  Close: <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><line x1="18" y1="6" x2="6" y2="18"></line><line x1="6" y1="6" x2="18" y2="18"></line></svg>
};

interface UserSidebarProps {
  userRole?: string;
}

export function UserSidebar({ userRole = "patient" }: UserSidebarProps) {
  const pathname = usePathname();

  const menuItems = [
    { label: "Home", href: "/user/dashboard", icon: Icons.Home },
    userRole === "caregiver" && { label: "Upload Patient DNA", href: "/user/upload-dna", icon: Icons.Upload },
    { 
      label: userRole === "caregiver" ? "Patient Results" : "My Health Insights", 
      href: "/user/results", 
      icon: Icons.Results 
    },
    { label: "Find Specialists", href: "/user/specialists", icon: Icons.Specialists },
    { label: "Reports", href: "/user/reports", icon: Icons.Reports },
  ].filter((item): item is Exclude<typeof item, false | undefined> => !!item);

  const menuCategories = [
    {
      title: "MENU",
      items: menuItems
    }
  ];

  const [isCollapsed, setIsCollapsed] = useState(false);
  const [isMobileOpen, setIsMobileOpen] = useState(false);
  const [openCategories, setOpenCategories] = useState<Record<string, boolean>>({
    MENU: true,
  });

  const toggleCategory = (title: string) => {
    setOpenCategories((prev) => ({
      ...prev,
      [title]: !prev[title],
    }));
  };

  useEffect(() => {
    const handleToggle = () => setIsMobileOpen((prev) => !prev);
    const handleClose = () => setIsMobileOpen(false);

    window.addEventListener("toggleMobileSidebar", handleToggle);
    window.addEventListener("closeMobileSidebar", handleClose);

    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") setIsMobileOpen(false);
    };
    window.addEventListener("keydown", handleKeyDown);

    return () => {
      window.removeEventListener("toggleMobileSidebar", handleToggle);
      window.removeEventListener("closeMobileSidebar", handleClose);
      window.removeEventListener("keydown", handleKeyDown);
    };
  }, []);

  useEffect(() => {
    setIsMobileOpen(false);
  }, [pathname]);

  return (
    <>
      {isMobileOpen && (
        <div 
          className={styles.mobileBackdrop} 
          onClick={() => setIsMobileOpen(false)} 
          aria-label="Close menu"
        />
      )}
      <aside 
        className={`${styles.sidebar} ${isCollapsed ? styles.collapsed : ""} ${isMobileOpen ? styles.mobileOpen : ""}`}
        aria-label="Patient Portal Navigation"
      >
        <div className={styles.brand}>
          <div className={styles.brandLeft}>
            <Image src="/dna-icon.svg" alt="GeneHub" width={26} height={26} className={styles.logo} />
            {(!isCollapsed || isMobileOpen) && <span className={styles.brandTitle}>GeneHub</span>}
          </div>
          <button 
            className={styles.collapseIcon} 
            onClick={() => setIsCollapsed(!isCollapsed)}
            aria-label="Toggle Sidebar"
          >
            {Icons.ChevronLeft}
          </button>
          <button 
            className={styles.mobileCloseBtn}
            onClick={() => setIsMobileOpen(false)}
            aria-label="Close Sidebar"
          >
            {Icons.Close}
          </button>
        </div>

        <nav className={styles.nav}>
          {menuCategories.map((category) => {
            const isOpen = openCategories[category.title];

            return (
              <div key={category.title} className={styles.categoryBlock}>
                <button 
                  className={styles.sectionTitle} 
                  onClick={() => (!isCollapsed || isMobileOpen) && toggleCategory(category.title)}
                  title={isCollapsed && !isMobileOpen ? category.title : ""}
                >
                  {(!isCollapsed || isMobileOpen) && <span className={styles.sectionTitleText}>{category.title}</span>}
                  {(!isCollapsed || isMobileOpen) && (
                    <span className={`${styles.chevron} ${isOpen ? styles.chevronOpen : ""}`}>
                      {Icons.ChevronDown}
                    </span>
                  )}
                  {isCollapsed && !isMobileOpen && <span className={styles.collapsedCategoryDivider} />}
                </button>
                
                <ul className={`${styles.menu} ${!isOpen && (!isCollapsed || isMobileOpen) ? styles.menuClosed : ""}`}>
                  {category.items.map((item) => {
                    const isActive = pathname === item.href;
                    return (
                      <li key={item.href}>
                        <Link 
                          href={item.href} 
                          className={`${styles.link} ${isActive ? styles.active : ""}`} 
                          title={item.label}
                          onClick={() => setIsMobileOpen(false)}
                        >
                          <span className={styles.icon}>{item.icon}</span>
                          {(!isCollapsed || isMobileOpen) && <span className={styles.linkText}>{item.label}</span>}
                        </Link>
                      </li>
                    );
                  })}
                </ul>
              </div>
            );
          })}
        </nav>
      </aside>
    </>
  );
}
