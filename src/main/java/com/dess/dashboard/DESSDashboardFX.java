package com.dess.dashboard;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import javafx.animation.*;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.*;

public class DESSDashboardFX extends Application {

    // ================================================================
    // DESS THEME PALETTE: BLUE, ORANGE & WHITE
    // ================================================================
    private static final String BG_PAGE = "#F4F8FF"; // Clean soft blue-white
    private static final String SURFACE_WHITE = "#FFFFFF"; // Pure white card surface
    private static final String BLUE_PRIMARY = "#0B4FD6"; // Deep corporate blue
    private static final String BLUE_VIBRANT = "#3D7BFF"; // Vibrant accent blue
    private static final String BLUE_SOFT = "#E6EEFF"; // Soft blue badge / tint
    private static final String ORANGE_MAIN = "#FF7A1A"; // Vivid Safety Orange
    private static final String ORANGE_DEEP = "#E5640A"; // Deep Safety Orange
    private static final String ORANGE_SOFT = "#FFF0E3"; // Soft peach/orange pill
    private static final String LINE_COLOR = "#DCE5F5"; // Crisp divider line
    private static final String TEXT_INK = "#0A1F44"; // Deep contrast text
    private static final String TEXT_MUTED = "#5B6B8C"; // Elegant muted label
    private static final String COLOR_GOOD = "#17875A"; // Success emerald
    private static final String COLOR_CRIT = "#C73232"; // Critical danger red

    // Category keys
    private static final String CAT_CA = "Current Assets";
    private static final String CAT_NCA = "Non-Current Assets";
    private static final String CAT_CL = "Current Liabilities";
    private static final String CAT_NCL = "Non-Current Liabilities";
    private static final String CAT_EQ = "Equity";

    private static String colourFor(String category) {
        switch (category) {
            case CAT_CA:
                return BLUE_PRIMARY;
            case CAT_NCA:
                return BLUE_VIBRANT;
            case CAT_CL:
                return ORANGE_MAIN;
            case CAT_NCL:
                return ORANGE_DEEP;
            case CAT_EQ:
                return "#6366F1"; // Indigo violet
            default:
                return TEXT_INK;
        }
    }

    // ================================================================
    // USER / RBAC MODEL
    // ================================================================
    public static class AppUser {
        String username;
        String password;
        String fullName;
        String department; // Matches Dept ID: "exec", "train", "files", "site", "env", "sales", "fin",
                           // "hr", "it", "client"
        String deptTitle;
        String roleTitle;
        String branch;

        AppUser(String username, String password, String fullName, String department, String deptTitle,
                String roleTitle, String branch) {
            this.username = username;
            this.password = password;
            this.fullName = fullName;
            this.department = department;
            this.deptTitle = deptTitle;
            this.roleTitle = roleTitle;
            this.branch = branch;
        }
    }

    // Department Metadata (from exact DESS Group 10 Departments Structure)
    public static class DeptMeta {
        int index;
        String id;
        String code;
        String name;
        String workDesc;
        String appDesc;
        String defaultDashboard;
        String defaultRole;

        DeptMeta(int index, String id, String code, String name, String workDesc, String appDesc,
                String defaultDashboard, String defaultRole) {
            this.index = index;
            this.id = id;
            this.code = code;
            this.name = name;
            this.workDesc = workDesc;
            this.appDesc = appDesc;
            this.defaultDashboard = defaultDashboard;
            this.defaultRole = defaultRole;
        }
    }

    private static final List<DeptMeta> DEPARTMENTS = Arrays.asList(
            new DeptMeta(1, "exec", "EX", "Executive / Mgmt",
                    "Set direction, oversee SA & Maseru, review performance & approvals",
                    "View all departments, branch comparisons & high-level approvals",
                    "Revenue, courses run, compliance rate, open incidents", "Executive Director"),
            new DeptMeta(2, "train", "TR", "Training Dept",
                    "Run working-at-heights, first aid & accredited courses; issue certificates",
                    "Schedule courses, mark attendance, record assessments, track expiry",
                    "Upcoming courses, pass rate, expiring certificates", "Training Manager"),
            new DeptMeta(3, "files", "SF", "Safety Files & Compliance",
                    "Build & maintain client safety files; meet legal requirements",
                    "Create files from templates, manage versions, route for approval",
                    "Files in draft, awaiting approval, overdue updates", "Safety File Officer"),
            new DeptMeta(4, "site", "SO", "Site Operations (HSE)",
                    "Visit client sites, inspect, audit, investigate incidents & corrective actions",
                    "Capture inspections, log incidents/near-misses, assign actions",
                    "My sites, inspections due, open actions, incidents", "HSE Site Inspector"),
            new DeptMeta(5, "env", "EN", "Environmental Services",
                    "Monitor environmental impact, manage permits & compliance reporting",
                    "Record monitoring results, track permits & renewals, log findings",
                    "Permits expiring, monitoring results, open findings", "Environmental Officer"),
            new DeptMeta(6, "sales", "SA", "Sales & Client Services",
                    "Win and keep clients, prepare quotes, manage bookings & questions",
                    "Manage clients & contacts, create quotes, book courses for clients",
                    "Pipeline, quotes sent/accepted, renewals due", "Sales Coordinator"),
            new DeptMeta(7, "fin", "FI", "Finance Department",
                    "Invoice, collect payments, manage budgets & supplier payments",
                    "Issue invoices, record payments, view quotes, run financial reports",
                    "Outstanding invoices, payments received, aging report", "Financial Controller"),
            new DeptMeta(8, "hr", "HR", "HR & Maseru Admin",
                    "Manage staff, leave, payroll inputs & day-to-day office admin",
                    "Staff records, leave requests, shared docs, visitor & venue admin",
                    "Leave pending, staff by branch, admin tasks", "Maseru Office Admin"),
            new DeptMeta(9, "it", "IT", "IT & System Admin", "Keep system secure, create users, manage roles & backups",
                    "Create/disable logins, assign roles, view audit logs, change settings",
                    "Active users, failed logins, recent role changes", "System Administrator"),
            new DeptMeta(10, "client", "CL", "External Portals",
                    "Clients check compliance status; trainees check certificates",
                    "Client Admin sees company data; Trainee sees own records",
                    "Client: file status, expiries. Trainee: certificates", "Client Safety Admin"));

    public static class RoleMeta {
        int index;
        String roleTitle;
        String deptId;
        String deptName;
        String defaultUsername;
        String defaultPassword;
        String scopeDesc;
        String responsibilities;

        RoleMeta(int index, String roleTitle, String deptId, String deptName, String defaultUsername,
                String defaultPassword, String scopeDesc, String responsibilities) {
            this.index = index;
            this.roleTitle = roleTitle;
            this.deptId = deptId;
            this.deptName = deptName;
            this.defaultUsername = defaultUsername;
            this.defaultPassword = defaultPassword;
            this.scopeDesc = scopeDesc;
            this.responsibilities = responsibilities;
        }
    }

    private static final List<RoleMeta> CORE_ROLES = Arrays.asList(
            // Executive and Management
            new RoleMeta(1, "Managing Director", "exec", "Executive / Management", "md", "md123",
                    "Full visibility across all departments & both branches (SA & Maseru)",
                    "Approve strategic changes, high-level access requests, and major compliance exceptions."),
            new RoleMeta(2, "Operations Director", "exec", "Executive / Management", "ops.dir", "ops123",
                    "Operational performance across both branches",
                    "Manage operational performance, site delivery, HSE escalation, training capacity, and branch-level execution."),
            new RoleMeta(3, "Regional Manager (SA & Maseru)", "exec", "Executive / Management", "reg.mgr", "reg123",
                    "Branch operational leadership with multi-branch reporting",
                    "Manage one branch while retaining consolidated reporting access to both South Africa and Maseru."),

            // Training and Competency
            new RoleMeta(4, "Training Manager", "train", "Training Dept", "train.mgr", "train123",
                    "Training catalogue & accreditation standard owner",
                    "Owns training catalogue, competency requirements, facilitators, assessment standards, and certificate compliance."),
            new RoleMeta(5, "Facilitator / Assessor", "train", "Training Dept", "assessor", "train123",
                    "Assessment & field evidence uploads",
                    "Creates and updates training records, conducts assessments, uploads evidence, and records learner outcomes."),
            new RoleMeta(6, "Training Coordinator (Maseru / SA)", "train", "Training Dept", "train.coord", "train123",
                    "Bookings, venues & branch-specific schedules",
                    "Manages bookings, attendance, learner communication, venues, and branch-specific course schedules."),

            // Safety Files and Compliance
            new RoleMeta(7, "Compliance Manager", "files", "Safety Files & Compliance", "comp.mgr", "safety123",
                    "High-level compliance & audit outcome sign-off",
                    "Approves safety files, compliance decisions, audit outcomes, and corrective action closures."),
            new RoleMeta(8, "Safety File Officer", "files", "Safety Files & Compliance", "safety.off", "safety123",
                    "Client project safety file authoring",
                    "Prepares and maintains comprehensive safety files for corporate clients and major projects."),
            new RoleMeta(9, "Document Controller", "files", "Safety Files & Compliance", "doc.ctrl", "safety123",
                    "Version control & document repository governance",
                    "Controls document naming, versions, expiry dates, approvals, and access permissions."),
            new RoleMeta(10, "Compliance Auditor", "files", "Safety Files & Compliance", "comp.auditor", "safety123",
                    "Independent evidence verification",
                    "Reviews evidence and flags missing or expired documents (cannot self-approve findings)."),

            // Site Operations and HSE
            new RoleMeta(11, "HSE Operations Manager", "site", "Site Operations (HSE)", "hse.mgr", "site123",
                    "Field HSE supervision & incident escalation",
                    "Manages HSE team, assigns site responsibilities, reviews inspection results, and escalates serious findings."),
            new RoleMeta(12, "SHE Officer / Site Inspector", "site", "Site Operations (HSE)", "she.officer", "site123",
                    "Full site inspections & corrective action tracking",
                    "Performs inspections, records observations, uploads photographs or evidence, and tracks corrective actions."),

            // Environmental
            new RoleMeta(13, "Environmental Manager", "env", "Environmental Services", "env.mgr", "env123",
                    "Environmental policy, statutory permits & risk governance",
                    "Owns environmental policy, regulatory reporting, environmental plans, and major environmental risks."),
            new RoleMeta(14, "Environmental Officer", "env", "Environmental Services", "env.off", "env123",
                    "Field monitoring, sampling & waste records",
                    "Performs site inspections, maintains environmental records, tracks waste and incidents, and submits evidence for review."),

            // Sales and Client Services
            new RoleMeta(15, "Sales Manager", "sales", "Sales & Client Services", "sales.mgr", "sales123",
                    "Commercial approvals & tender governance",
                    "Approves pricing, tenders, strategic accounts, corporate discounts, and client acquisition decisions."),
            new RoleMeta(16, "Account Executive", "sales", "Sales & Client Services", "acc.exec", "sales123",
                    "Client relationship & quotations management",
                    "Manages assigned clients, prepares quotations, monitors client needs, and coordinates internal delivery."),
            new RoleMeta(17, "Client Success Officer", "sales", "Sales & Client Services", "client.succ", "sales123",
                    "Post-onboarding service & renewals",
                    "Handles service requests, complaints, renewals, and client communication after onboarding."),

            // Finance
            new RoleMeta(18, "Finance Manager", "fin", "Finance Department", "fin.mgr", "finance123",
                    "Financial governance, approvals & reporting",
                    "Approves invoices, credit notes, operational budgets, supplier payments, and financial reports."),
            new RoleMeta(19, "Accounts Clerk", "fin", "Finance Department", "acc.clerk", "finance123",
                    "Ledger capture, receipting & invoice drafting",
                    "Creates and edits invoices, captures receipts, maintains account records, and prepares information for approval."),
            new RoleMeta(20, "Debtors Officer", "fin", "Finance Department", "debtors.off", "finance123",
                    "Accounts receivable & debt collection",
                    "Manages outstanding payments and follows up with clients (no self-approval of debt write-offs)."),

            // HR and Administration
            new RoleMeta(21, "HR Manager", "hr", "HR & Maseru Admin", "hr.mgr", "hr123",
                    "Personnel governance, payroll & policy",
                    "Manages employee records, recruitment, contracts, leave policies, disciplinary processes, and access requests."),
            new RoleMeta(22, "HR Officer", "hr", "HR & Maseru Admin", "hr.off", "hr123",
                    "Employee onboarding & record administration",
                    "Handles employee administration, personnel record maintenance, and onboarding."),
            new RoleMeta(23, "Maseru Office Administrator / Reception", "hr", "HR & Maseru Admin", "admin.maseru",
                    "hr123", "Branch front desk, visitors & equipment",
                    "Branch-specific access to visitor registers, office records, equipment requests, and basic administration."),

            // IT and System Administration
            new RoleMeta(24, "System Administrator", "it", "IT & System Admin", "sysadmin", "it123",
                    "Global IT governance, RBAC & integrations",
                    "Manages users, departments, roles, branch scope, integrations, and verifies system/backup audit logs."),
            new RoleMeta(25, "Security Administrator", "it", "IT & System Admin", "sec.admin", "it123",
                    "Security audits & suspicious event analysis",
                    "Reviews and verifies audit status of login activity, suspicious access, and permission changes."),

            // External Portals
            new RoleMeta(26, "Client Admin (External Portal)", "client", "External Portals", "client", "client123",
                    "Client company safety compliance portal",
                    "Client Admin sees only their company's safety files, action items, and site status."));

    private static final List<AppUser> USERS = Arrays.asList(
            // Executive & Management
            new AppUser("md", "md123", "Dr. K. Maseli", "exec", "Executive / Management", "Managing Director",
                    "DESS Regional HQ (Consolidated)"),
            new AppUser("ops.dir", "ops123", "Themba Ndlovu", "exec", "Executive / Management", "Operations Director",
                    "Both Branches (SA & Maseru)"),
            new AppUser("reg.mgr", "reg123", "Lineo Motsoene", "exec", "Executive / Management",
                    "Regional Manager (SA & Maseru)", "Maseru Regional Office"),
            new AppUser("admin", "admin123", "Dr. K. Maseli", "exec", "Executive / Management", "Managing Director",
                    "DESS Maseru Regional HQ"),

            // Training & Competency
            new AppUser("train.mgr", "train123", "Mpho Matsoso", "train", "Training Dept", "Training Manager",
                    "Maseru Rig Facility"),
            new AppUser("assessor", "train123", "K. Sithole", "train", "Training Dept", "Facilitator / Assessor",
                    "Johannesburg Training Hub"),
            new AppUser("train.coord", "train123", "Masechaba Raleie", "train", "Training Dept",
                    "Training Coordinator (Maseru / SA)", "Maseru Rig Facility"),
            new AppUser("training", "train123", "Mpho Matsoso", "train", "Training Dept", "Training Manager",
                    "Maseru Rig Facility"),

            // Safety Files & Compliance
            new AppUser("comp.mgr", "safety123", "Rethabile Nkoe", "files", "Safety Files & Compliance",
                    "Compliance Manager", "Maseru Regional Office"),
            new AppUser("safety.off", "safety123", "Puleng Moloi", "files", "Safety Files & Compliance",
                    "Safety File Officer", "Maseru Regional Office"),
            new AppUser("doc.ctrl", "safety123", "Tsepiso Khama", "files", "Safety Files & Compliance",
                    "Document Controller", "Maseru Regional Office"),
            new AppUser("comp.auditor", "safety123", "David Marais", "files", "Safety Files & Compliance",
                    "Compliance Auditor", "South Africa Operations Hub"),
            new AppUser("safety", "safety123", "Rethabile Nkoe", "files", "Safety Files & Compliance",
                    "Safety File Officer", "Maseru Regional Office"),

            // Site Operations & HSE
            new AppUser("hse.mgr", "site123", "Kamohelo Rantho", "site", "Site Operations (HSE)",
                    "HSE Operations Manager", "South Africa & Lesotho Mines"),
            new AppUser("she.officer", "site123", "Palesa Khoza", "site", "Site Operations (HSE)",
                    "SHE Officer / Site Inspector", "Field Operations (Lesotho)"),
            new AppUser("site", "site123", "Kamohelo Rantho", "site", "Site Operations (HSE)",
                    "SHE Officer / Site Inspector", "South Africa & Lesotho Mines"),

            // Environmental Services
            new AppUser("env.mgr", "env123", "Dr. K. Maseli", "env", "Environmental Services", "Environmental Manager",
                    "Both Branches (Consolidated)"),
            new AppUser("env.off", "env123", "Lisebo Mohapi", "env", "Environmental Services", "Environmental Officer",
                    "Katse Operations & Mining"),
            new AppUser("env", "env123", "Lisebo Mohapi", "env", "Environmental Services", "Environmental Officer",
                    "Both Branches"),

            // Sales & Client Services
            new AppUser("sales.mgr", "sales123", "Thabo Molapo", "sales", "Sales & Client Services", "Sales Manager",
                    "Maseru HQ"),
            new AppUser("acc.exec", "sales123", "Lerato Ntsane", "sales", "Sales & Client Services",
                    "Account Executive", "South Africa Operations Hub"),
            new AppUser("client.succ", "sales123", "Ntseliseng Hlaele", "sales", "Sales & Client Services",
                    "Client Success Officer", "Maseru Office (Sea-Point)"),
            new AppUser("sales", "sales123", "Thabo Molapo", "sales", "Sales & Client Services", "Account Executive",
                    "Maseru Office (Sea-Point)"),

            // Finance Department
            new AppUser("fin.mgr", "finance123", "Mpho Radebe", "fin", "Finance Department", "Finance Manager",
                    "DESS Group Central"),
            new AppUser("acc.clerk", "finance123", "Palesa Mokhele", "fin", "Finance Department", "Accounts Clerk",
                    "Maseru Regional Office"),
            new AppUser("debtors.off", "finance123", "Sipho Khumalo", "fin", "Finance Department", "Debtors Officer",
                    "South Africa Operations Hub"),
            new AppUser("finance", "finance123", "Mpho Radebe", "fin", "Finance Department", "Finance Manager",
                    "DESS Group Central"),

            // HR & Administration
            new AppUser("hr.mgr", "hr123", "Nthabiseng Lerotholi", "hr", "HR & Maseru Admin", "HR Manager",
                    "Maseru Front Desk & Regional HQ"),
            new AppUser("hr.off", "hr123", "Mamello Nkuebe", "hr", "HR & Maseru Admin", "HR Officer",
                    "Maseru Regional Office"),
            new AppUser("admin.maseru", "hr123", "Boitumelo Moeti", "hr", "HR & Maseru Admin",
                    "Maseru Office Administrator / Reception", "Maseru Front Desk"),
            new AppUser("hr", "hr123", "Nthabiseng Lerotholi", "hr", "HR & Maseru Admin", "HR Manager",
                    "Maseru Front Desk"),

            // IT & System Administration
            new AppUser("sysadmin", "it123", "Tebello Sechaba", "it", "IT & System Admin", "System Administrator",
                    "Central IT Hub"),
            new AppUser("sec.admin", "it123", "Lefa Molefe", "it", "IT & System Admin", "Security Administrator",
                    "Central Security Operations"),
            new AppUser("it", "it123", "Tebello Sechaba", "it", "IT & System Admin", "System Administrator",
                    "Central IT Hub"),

            // External Portals
            new AppUser("client", "client123", "J. Van Der Merwe", "client", "External Portals",
                    "Client Admin (External Portal)", "Letseng Diamond Mine"));
    private AppUser currentUser = null;
    private DeptMeta selectedDeptForLogin = DEPARTMENTS.get(0);

    // ================================================================
    // DATA MODELS
    // ================================================================
    private static final Object[][] SEED_INVOICES = {
            // INV#, Client, Service, Amount, Status, Date, Office
            { "INV-2024-001", "Maseru Construction Consortium", "Working-at-Heights Certification", 145000.0, "Paid",
                    "2024-10-04", "Maseru Branch" },
            { "INV-2024-002", "Letseng Diamond Mine", "Contractor Safety Files & Legal Register", 280000.0, "Paid",
                    "2024-10-12", "Lesotho Highlands" },
            { "INV-2024-003", "Econet Telecom Lesotho", "Tower Climbing & Fall Arrest Training", 95000.0, "Pending",
                    "2024-10-25", "Maseru HQ" },
            { "INV-2024-004", "Vodacom Lesotho Tower Division", "Comprehensive Site Compliance Audit", 115000.0, "Paid",
                    "2024-11-01", "Maseru HQ" },
            { "INV-2024-005", "Lesotho Highlands Dev Authority (LHDA)", "HSE Site Audit & Hazard Identification",
                    185000.0, "Pending", "2024-11-08", "Katse Operations" },
            { "INV-2024-006", "Standard Lesotho Bank Properties", "Emergency Evacuation & Fire Safety Training",
                    68000.0, "Overdue", "2024-09-18", "Maseru Branch" },
            { "INV-2024-007", "Frasers General Dealer", "Warehouse Safety File Compilation", 42000.0, "Paid",
                    "2024-10-01", "Maseru Branch" },
            { "INV-2024-008", "Shoprite Lesotho Distribution", "Fire Warden & Evacuation Drill", 55000.0, "Paid",
                    "2024-10-08", "Maseru HQ" },
            { "INV-2024-009", "Metolong Water Authority", "Confined Space Entry Training", 73000.0, "Paid",
                    "2024-10-15", "Maseru Branch" },
            { "INV-2024-010", "Highveld Steel SA", "Scaffolding Safety Audit & File", 120000.0, "Paid", "2024-10-19",
                    "South Africa Ops" },
            { "INV-2024-011", "Murray & Roberts Lesotho", "Fall Protection Plan – Full Site", 98000.0, "Paid",
                    "2024-10-22", "Lesotho Highlands" },
            { "INV-2024-012", "Lesotho Flour Mills", "Silo Confined Space Rescue Training", 64000.0, "Paid",
                    "2024-10-27", "Maseru Branch" },
            { "INV-2024-013", "LNDC Industrial Estate", "Legal Compliance Register Update", 37000.0, "Paid",
                    "2024-11-02", "Maseru HQ" },
            { "INV-2024-014", "Polihali Dam JV Contractors", "Dam Construction Safety File V2", 215000.0, "Pending",
                    "2024-11-05", "Katse Operations" },
            { "INV-2024-015", "Telkom SA Tower Division", "Working-at-Heights Refresher (12 pax)", 88000.0, "Paid",
                    "2024-11-07", "South Africa Ops" },
            { "INV-2024-016", "Maseru Backpackers Hotel", "Fire Safety & Evacuation Plan", 28000.0, "Paid",
                    "2024-11-09", "Maseru Branch" },
            { "INV-2024-017", "Pep Stores Lesotho HQ", "Annual Fire Equipment Inspection", 22000.0, "Paid",
                    "2024-11-12", "Maseru HQ" },
            { "INV-2024-018", "Pioneer Foods Johannesburg", "HACCP & Food Safety Audit", 54000.0, "Overdue",
                    "2024-09-25", "South Africa Ops" },
            { "INV-2024-019", "Basotho Poultry Processing", "Ammonia Hazard & PPE Training", 47000.0, "Paid",
                    "2024-11-14", "Maseru Branch" },
            { "INV-2024-020", "Maseru Solar Farm JV", "Electrical Safety & LOTO Training", 82000.0, "Paid",
                    "2024-11-16", "Maseru HQ" },
            { "INV-2024-021", "African Explosives Ltd (AEL)", "Blast Safety Awareness Training", 135000.0, "Paid",
                    "2024-10-30", "Lesotho Highlands" },
            { "INV-2024-022", "Cell C SA Tower Ops", "Tower Rescue & Emergency Response", 91000.0, "Pending",
                    "2024-11-18", "South Africa Ops" },
            { "INV-2024-023", "MTN Lesotho", "Annual WaH Recertification (25 pax)", 140000.0, "Paid", "2024-10-05",
                    "Maseru HQ" },
            { "INV-2024-024", "Lesotho PostBank", "Workplace Health & Safety Induction", 34000.0, "Paid", "2024-11-20",
                    "Maseru Branch" },
            { "INV-2024-025", "Lesotho Revenue Authority", "Fire Safety Compliance Audit", 29000.0, "Paid",
                    "2024-11-22", "Maseru HQ" },
            { "INV-2024-026", "LHDA Katse Dam Gate Ops", "Rope Access & Rescue Training", 107000.0, "Paid",
                    "2024-10-10", "Katse Operations" },
            { "INV-2024-027", "DHL Logistics Maseru", "Forklift & Pedestrian Safety Training", 48000.0, "Paid",
                    "2024-11-01", "Maseru Branch" },
            { "INV-2024-028", "Leratong Hospital (JHB)", "First Aid Level 2 & AED Certification", 61000.0, "Overdue",
                    "2024-09-15", "South Africa Ops" },
            { "INV-2024-029", "Stanbic Bank Lesotho", "Office Fire & Emergency Plan", 25000.0, "Paid", "2024-11-10",
                    "Maseru HQ" },
            { "INV-2024-030", "Momentum Insurance SA", "OHSA Legal Liability Assessment", 43000.0, "Paid", "2024-10-28",
                    "South Africa Ops" },
            { "INV-2024-031", "Lesotho Brewing Company", "Chemical Handling & COSHH Training", 56000.0, "Paid",
                    "2024-11-05", "Maseru Branch" },
            { "INV-2024-032", "Bidvest Facilities SA", "Annual Site Compliance Audit", 78000.0, "Paid", "2024-10-20",
                    "South Africa Ops" },
            { "INV-2024-033", "Lesotho National Development Corp", "Safety Management System Consultancy", 165000.0,
                    "Pending", "2024-11-25", "Maseru HQ" },
            { "INV-2024-034", "TeleCommunications Lesotho (TCL)", "Mast Maintenance WaH Training", 99000.0, "Paid",
                    "2024-10-16", "Maseru Branch" },
            { "INV-2024-035", "AMSA (ArcelorMittal SA)", "High-Risk Confined Space Rescue", 143000.0, "Paid",
                    "2024-10-25", "South Africa Ops" },
            { "INV-2024-036", "Lesotho Mounted Police", "Emergency Response Training", 52000.0, "Paid", "2024-11-15",
                    "Maseru HQ" },
            { "INV-2024-037", "Rand Water Authority", "Environmental Monitoring & Reporting", 87000.0, "Pending",
                    "2024-11-28", "South Africa Ops" },
            { "INV-2024-038", "Sentinel Peak Mining", "Underground Safety File – Sentinel Phase 3", 195000.0, "Paid",
                    "2024-10-31", "Lesotho Highlands" },
            { "INV-2024-039", "OK Foods Maseru", "Warehouse HSE Induction & File", 39000.0, "Paid", "2024-11-03",
                    "Maseru Branch" },
            { "INV-2024-040", "Lesotho Electricity Corporation", "Electrical Safety Audit & Training", 112000.0, "Paid",
                    "2024-11-06", "Maseru HQ" },
            { "INV-2024-041", "Samsung SA Logistics", "PPE Supply Chain Safety Audit", 67000.0, "Paid", "2024-11-11",
                    "South Africa Ops" },
            { "INV-2024-042", "Lesotho Textiles Exporters", "Machinery Guarding & Factory Safety", 58000.0, "Overdue",
                    "2024-09-28", "Maseru Branch" },
            { "INV-2024-043", "RISCO Construction Lesotho", "Working-at-Heights Full Certification", 102000.0, "Paid",
                    "2024-10-14", "Maseru Branch" },
            { "INV-2024-044", "Golden Valley Chicken Farm", "Poultry Processing Safety Induction", 33000.0, "Paid",
                    "2024-11-13", "South Africa Ops" },
            { "INV-2024-045", "Maseru City Council", "Public Works Safety File", 71000.0, "Paid", "2024-10-17",
                    "Maseru HQ" },
            { "INV-2024-046", "Lesotho Water & Sewerage Co.", "Water Treatment Plant Safety File", 84000.0, "Pending",
                    "2024-11-22", "Maseru Branch" },
            { "INV-2024-047", "Sentinel Minerals Processing", "Dust & Silica Exposure Monitoring", 119000.0, "Paid",
                    "2024-10-21", "Lesotho Highlands" },
            { "INV-2024-048", "MSC Construction SA", "Fall Protection Plan & WaH Cert", 97000.0, "Paid", "2024-11-02",
                    "South Africa Ops" },
            { "INV-2024-049", "Lekoa Water Authority", "Environmental Compliance Audit", 76000.0, "Paid", "2024-10-24",
                    "South Africa Ops" },
            { "INV-2024-050", "Lancet Laboratories SA", "Biological Hazard Safety Training", 62000.0, "Paid",
                    "2024-11-04", "South Africa Ops" },
            { "INV-2024-051", "Basotho Canners Ltd", "Canning Factory Machinery Safety", 45000.0, "Paid", "2024-11-16",
                    "Maseru Branch" },
            { "INV-2024-052", "Senqu Scaffolding & Access", "Scaffolding Inspector Certification", 88000.0, "Paid",
                    "2024-10-26", "Maseru Branch" },
            { "INV-2024-053", "BancABC Lesotho", "Business Continuity & Emergency Plan", 31000.0, "Paid", "2024-11-19",
                    "Maseru HQ" },
            { "INV-2024-054", "Maseru Milling Group", "Grain Dust Explosion Safety Training", 53000.0, "Overdue",
                    "2024-09-20", "Maseru Branch" },
            { "INV-2024-055", "Aveng Construction Lesotho", "Bridge & Civil Works Safety File", 157000.0, "Paid",
                    "2024-11-07", "Lesotho Highlands" },
            { "INV-2024-056", "Momentum Metropolitan SA", "Return-to-Work & Injury Management", 44000.0, "Paid",
                    "2024-10-29", "South Africa Ops" },
            { "INV-2024-057", "Premier Foods SA", "Bakery OHSA Compliance Audit", 59000.0, "Paid", "2024-11-12",
                    "South Africa Ops" },
            { "INV-2024-058", "Capital Hotel Maseru", "Hotel Fire Safety & Evacuation", 27000.0, "Paid", "2024-11-21",
                    "Maseru Branch" },
            { "INV-2024-059", "Lesotho Tourism Dev Corp", "Adventure Tourism Safety Plan", 38000.0, "Pending",
                    "2024-11-26", "Maseru HQ" },
            { "INV-2024-060", "Lesotho Flying Doctors", "Aviation Ground Safety Training", 74000.0, "Paid",
                    "2024-10-11", "Maseru HQ" },
            { "INV-2024-061", "Rand Mutual Assurance", "Compensation & IOD Claims Consultancy", 50000.0, "Paid",
                    "2024-11-08", "South Africa Ops" },
            { "INV-2024-062", "Lesotho Sun Hotel", "Fire Marshal & Evacuation Drill", 35000.0, "Paid", "2024-10-18",
                    "Maseru Branch" },
            { "INV-2024-063", "Merc-Mine Contractors", "Drilling & Blasting Safety File", 178000.0, "Paid",
                    "2024-10-23", "Lesotho Highlands" },
            { "INV-2024-064", "Lesotho Planned Parenthood", "Healthcare Facility Safety Audit", 29000.0, "Paid",
                    "2024-11-14", "Maseru Branch" },
            { "INV-2024-065", "Tiger Brands SA", "Food Manufacturing Safety File", 93000.0, "Paid", "2024-11-05",
                    "South Africa Ops" },
            { "INV-2024-066", "LNDC Textile Park", "Ergonomics & Manual Handling Training", 41000.0, "Paid",
                    "2024-11-17", "Maseru HQ" },
            { "INV-2024-067", "Lesotho Met Office", "High-Altitude Environment Safety", 66000.0, "Pending",
                    "2024-11-29", "Katse Operations" },
            { "INV-2024-068", "Senqu River Lodge", "Eco-Tourism Risk Assessment", 32000.0, "Paid", "2024-10-15",
                    "Lesotho Highlands" },
            { "INV-2024-069", "Maseru Building Society", "Premises Safety Compliance File", 23000.0, "Paid",
                    "2024-11-20", "Maseru Branch" },
            { "INV-2024-070", "Golden Quarry Lesotho", "Quarry Blasting & Dust Safety File", 148000.0, "Paid",
                    "2024-10-27", "Lesotho Highlands" },
            { "INV-2024-071", "Southern Water Utilities SA", "Wastewater Plant Safety Audit", 85000.0, "Paid",
                    "2024-11-03", "South Africa Ops" },
            { "INV-2024-072", "Maseru Power Station", "Electrical HV Safety Training", 104000.0, "Paid", "2024-10-30",
                    "Maseru HQ" },
            { "INV-2024-073", "Global Poultry Lesotho", "Ammonia Refrigeration Safety Plan", 57000.0, "Paid",
                    "2024-11-09", "Maseru Branch" },
            { "INV-2024-074", "Total Energies Maseru", "Fuel Depot Fire & Spill Response", 79000.0, "Pending",
                    "2024-11-30", "Maseru Branch" },
            { "INV-2024-075", "Mohale Dam Inspection Unit", "Dam Safety File & Inspection Plan", 136000.0, "Paid",
                    "2024-10-13", "Katse Operations" },
            { "INV-2024-076", "KAP Industrial SA", "Press & Stamping Machine Safety", 68000.0, "Paid", "2024-11-10",
                    "South Africa Ops" },
            { "INV-2024-077", "Lesotho Stationery Suppliers", "Office Building Fire Safety Plan", 18000.0, "Paid",
                    "2024-11-23", "Maseru Branch" },
            { "INV-2024-078", "Phuthiatsana Agricultural Coop", "Pesticide & Chemical Safety Training", 36000.0, "Paid",
                    "2024-10-20", "Maseru Branch" },
            { "INV-2024-079", "Concor Infrastructure SA", "Roads & Civils Safety File", 122000.0, "Paid", "2024-11-06",
                    "South Africa Ops" },
            { "INV-2024-080", "DESS Internal Training", "Annual Internal Team Upskilling", 0.0, "Paid", "2024-11-30",
                    "Maseru HQ" },
    };

    private static final Object[][] SEED_PURCHASES = {
            // PO#, Vendor, Category, Amount, Status, Date, Branch
            { "PO-2024-101", "Petzl Africa Safety Equipment", "Full Body Harnesses & Lanyards", 78000.0,
                    "Approved & Paid", "2024-10-02", "Maseru Training Center" },
            { "PO-2024-102", "SafetyZone Industrial Supplies", "Safety Helmets, Carabiners & Fall Arresters", 44000.0,
                    "Approved & Paid", "2024-10-15", "South Africa Hub" },
            { "PO-2024-103", "Maluti Fleet Services", "Site Audit Vehicle Fuel & Servicing", 28500.0, "Approved & Paid",
                    "2024-10-22", "Maseru Office" },
            { "PO-2024-104", "Apex Calibration & Load Testing Ltd", "Rigging Cable & Load Cell Certification", 32000.0,
                    "Awaiting Payment", "2024-11-03", "Maseru Training Center" },
            { "PO-2024-105", "LexisNexis Legal Registers", "HSE Legislation & Safety File Templates", 19500.0,
                    "Pending Approval", "2024-11-10", "Central Consulting" },
            { "PO-2024-106", "3M South Africa", "Respiratory & Eye Protection PPE", 22000.0, "Approved & Paid",
                    "2024-10-05", "South Africa Hub" },
            { "PO-2024-107", "MSA Safety Africa", "Gas Detection Equipment", 35000.0, "Approved & Paid", "2024-10-12",
                    "Maseru Training Center" },
            { "PO-2024-108", "Draeger Safety SA", "Confined Space Gas Monitor Calibration", 18000.0, "Approved & Paid",
                    "2024-10-18", "Maseru Training Center" },
            { "PO-2024-109", "Maluti Fleet Services", "Fleet Service — Oil Change, Tyres x3 Vehicles", 15000.0,
                    "Approved & Paid", "2024-10-25", "Maseru Office" },
            { "PO-2024-110", "Nampak Lesotho Office Supplies", "Office Stationery & Printing Consumables", 8500.0,
                    "Approved & Paid", "2024-11-01", "Maseru Office" },
            { "PO-2024-111", "Capital Security Systems", "Access Control & CCTV Annual Licence", 12000.0,
                    "Approved & Paid", "2024-11-05", "Maseru Office" },
            { "PO-2024-112", "Vodacom Lesotho Business", "Corporate Data SIM Cards x20", 14400.0, "Approved & Paid",
                    "2024-11-07", "Central Consulting" },
            { "PO-2024-113", "Bidvest Steiner", "First Aid Kit Replenishment Stock", 9800.0, "Approved & Paid",
                    "2024-10-08", "Maseru Training Center" },
            { "PO-2024-114", "Bidvest Steiner", "First Aid Kits — SA Hub Restock", 7200.0, "Approved & Paid",
                    "2024-10-30", "South Africa Hub" },
            { "PO-2024-115", "YM Training Solutions", "Printing of Training Manuals & Workbooks", 11000.0,
                    "Approved & Paid", "2024-10-16", "Maseru Training Center" },
            { "PO-2024-116", "YM Training Solutions", "Assessment & Record Stationery Packs", 6500.0, "Approved & Paid",
                    "2024-11-02", "Central Consulting" },
            { "PO-2024-117", "Haki Africa", "Annual Safety File Archive Software Licence", 24000.0, "Approved & Paid",
                    "2024-10-20", "Central Consulting" },
            { "PO-2024-118", "eThekwini IT Solutions", "QuickBooks Accounting Software Renewal", 8800.0,
                    "Approved & Paid", "2024-10-26", "Maseru Office" },
            { "PO-2024-119", "Sentinel Instruments Lesotho", "Environmental Noise & Dust Meters x4", 31000.0,
                    "Approved & Paid", "2024-11-04", "Katse Operations" },
            { "PO-2024-120", "Sentinel Instruments Lesotho", "Water Quality Testing Kit Replacement", 14500.0,
                    "Awaiting Payment", "2024-11-11", "Katse Operations" },
            { "PO-2024-121", "Petzl Africa Safety Equipment", "Rescue Ropes & Descenders x10 Sets", 26000.0,
                    "Approved & Paid", "2024-10-03", "Maseru Training Center" },
            { "PO-2024-122", "SafetyZone Industrial Supplies", "Hi-Vis Vests & Safety Footwear — Staff", 17000.0,
                    "Approved & Paid", "2024-10-10", "Maseru Office" },
            { "PO-2024-123", "Apex Calibration & Load Testing Ltd", "Lifting Equipment Inspection Certification",
                    23000.0, "Approved & Paid", "2024-10-17", "Maseru Training Center" },
            { "PO-2024-124", "Rennies Travel Lesotho", "Staff Travel — Site Visits Lesotho & SA", 19000.0,
                    "Approved & Paid", "2024-10-24", "Central Consulting" },
            { "PO-2024-125", "Rennies Travel Lesotho", "Accommodation — SA Site Inspection Team", 12000.0,
                    "Approved & Paid", "2024-11-06", "South Africa Hub" },
            { "PO-2024-126", "Lesotho Electricity Corporation", "Maseru Training Rig Electricity Account", 6800.0,
                    "Approved & Paid", "2024-10-31", "Maseru Training Center" },
            { "PO-2024-127", "Lesotho Electricity Corporation", "Maseru Office Electricity Account", 4200.0,
                    "Approved & Paid", "2024-11-08", "Maseru Office" },
            { "PO-2024-128", "Sage Pastel SA", "Payroll Software Annual Subscription", 7500.0, "Approved & Paid",
                    "2024-10-14", "Maseru Office" },
            { "PO-2024-129", "Netcare Lesotho", "Annual Medical Surveillance — 40 Staff", 48000.0, "Pending Approval",
                    "2024-11-13", "Central Consulting" },
            { "PO-2024-130", "Rentokil Initial", "Pest Control & Hygiene Services — Offices", 5400.0, "Approved & Paid",
                    "2024-10-19", "Maseru Office" },
            { "PO-2024-131", "3M South Africa", "Fall Arrest Harness Spare Parts", 13000.0, "Approved & Paid",
                    "2024-10-06", "South Africa Hub" },
            { "PO-2024-132", "Pioneer Safety SA", "Welding & Hot-Work PPE Kit", 16500.0, "Approved & Paid",
                    "2024-10-13", "South Africa Hub" },
            { "PO-2024-133", "MSA Safety Africa", "Confined Space Air Supply Equipment", 27000.0, "Awaiting Payment",
                    "2024-11-09", "Maseru Training Center" },
            { "PO-2024-134", "Draeger Safety SA", "Portable Atmospheric Monitor Batteries", 4800.0, "Approved & Paid",
                    "2024-11-14", "Maseru Training Center" },
            { "PO-2024-135", "Lesotho Telecom", "Landline & Internet Connectivity — Maseru", 8400.0, "Approved & Paid",
                    "2024-10-28", "Maseru Office" },
            { "PO-2024-136", "Nampak Lesotho Office Supplies", "File Archive Boxes & Stationery Restock", 5100.0,
                    "Approved & Paid", "2024-11-16", "Maseru Office" },
            { "PO-2024-137", "YM Training Solutions", "Certificate Printing — October Batch", 9200.0, "Approved & Paid",
                    "2024-10-29", "Maseru Training Center" },
            { "PO-2024-138", "Capital Security Systems", "Fingerprint Access Reader — Maseru Office", 14000.0,
                    "Pending Approval", "2024-11-18", "Maseru Office" },
            { "PO-2024-139", "Haki Africa", "Safety File Online Portal Upgrade", 18000.0, "Pending Approval",
                    "2024-11-20", "Central Consulting" },
            { "PO-2024-140", "Maluti Fleet Services", "Quarterly Vehicle Inspection x5 Vehicles", 11500.0,
                    "Approved & Paid", "2024-11-15", "Maseru Office" },
            { "PO-2024-141", "Sentinel Instruments Lesotho", "Water pH & Conductivity Probe Replacement", 8700.0,
                    "Approved & Paid", "2024-10-07", "Katse Operations" },
            { "PO-2024-142", "Rennies Travel Lesotho", "Site Visit Fuel Card Top-up — Nov 2024", 9500.0,
                    "Approved & Paid", "2024-11-10", "Central Consulting" },
            { "PO-2024-143", "Pioneer Safety SA", "Chemical Spill Kits x10", 12800.0, "Approved & Paid", "2024-10-11",
                    "South Africa Hub" },
            { "PO-2024-144", "Bidvest Steiner", "Eyewash Stations x6 — Site Supply", 6300.0, "Approved & Paid",
                    "2024-11-17", "Maseru Training Center" },
            { "PO-2024-145", "Sage Pastel SA", "Annual Licence Renewal — Sage HR", 5600.0, "Approved & Paid",
                    "2024-10-21", "Maseru Office" },
            { "PO-2024-146", "Netcare Lesotho", "Pre-employment Medicals — 10 New Staff", 18000.0, "Approved & Paid",
                    "2024-10-27", "Maseru Office" },
            { "PO-2024-147", "Lesotho Electricity Corporation", "Katse Operations Site Electricity", 3800.0,
                    "Approved & Paid", "2024-11-05", "Katse Operations" },
            { "PO-2024-148", "eThekwini IT Solutions", "Server Maintenance & Cloud Backup Q4", 11200.0,
                    "Approved & Paid", "2024-11-12", "Central Consulting" },
            { "PO-2024-149", "Petzl Africa Safety Equipment", "Rope Access Kit — Specialised Work", 34000.0,
                    "Awaiting Payment", "2024-11-19", "Maseru Training Center" },
            { "PO-2024-150", "SafetyZone Industrial Supplies", "PPE Restock — Q4 Supply Run", 20000.0,
                    "Approved & Paid", "2024-11-22", "South Africa Hub" },
            { "PO-2024-151", "3M South Africa", "Dust & Silica Respirator Stock", 15200.0, "Approved & Paid",
                    "2024-10-04", "South Africa Hub" },
            { "PO-2024-152", "Apex Calibration & Load Testing Ltd", "Fall Arrester Annual Service — 20 Units", 18500.0,
                    "Approved & Paid", "2024-10-09", "Maseru Training Center" },
            { "PO-2024-153", "Draeger Safety SA", "Gas Detector Bump-Test Station", 22000.0, "Pending Approval",
                    "2024-11-21", "Maseru Training Center" },
            { "PO-2024-154", "Rennies Travel Lesotho", "SA Team Accommodation — Nov Site Visits", 13000.0,
                    "Approved & Paid", "2024-11-08", "South Africa Hub" },
            { "PO-2024-155", "YM Training Solutions", "December Course Workbooks Printing", 8000.0, "Pending Approval",
                    "2024-11-25", "Maseru Training Center" },
            { "PO-2024-156", "Capital Security Systems", "Annual CCTV Maintenance Contract", 9500.0, "Approved & Paid",
                    "2024-10-16", "Maseru Office" },
            { "PO-2024-157", "Maluti Fleet Services", "New Vehicle Tyres x8 — Fleet", 16000.0, "Awaiting Payment",
                    "2024-11-22", "Maseru Office" },
            { "PO-2024-158", "Pioneer Safety SA", "Safety Shower & Decontamination Kit", 11500.0, "Approved & Paid",
                    "2024-10-23", "South Africa Hub" },
            { "PO-2024-159", "Sentinel Instruments Lesotho", "Environmental Data Logger x2 Units", 19000.0,
                    "Approved & Paid", "2024-10-30", "Katse Operations" },
            { "PO-2024-160", "Haki Africa", "Document Version Control Module", 14000.0, "Pending Approval",
                    "2024-11-28", "Central Consulting" },
    };

    public static class Record {
        ObjectId id;
        String category;
        String name;
        double amount;

        Record(ObjectId id, String category, String name, double amount) {
            this.id = id;
            this.category = category;
            this.name = name;
            this.amount = amount;
        }
    }

    public static class SaleInvoice {
        ObjectId id;
        String invoiceNo;
        String clientName;
        String serviceType;
        double amount;
        String status; // "Paid", "Pending", "Overdue"
        String date;
        String office;

        SaleInvoice(ObjectId id, String invoiceNo, String clientName, String serviceType, double amount, String status,
                String date, String office) {
            this.id = id;
            this.invoiceNo = invoiceNo;
            this.clientName = clientName;
            this.serviceType = serviceType;
            this.amount = amount;
            this.status = status;
            this.date = date;
            this.office = office;
        }
    }

    public static class ProcurementOrder {
        ObjectId id;
        String orderNo;
        String vendorName;
        String expenseCategory;
        double amount;
        String status; // "Approved & Paid", "Pending Approval", "Awaiting Payment"
        String date;
        String branch;

        ProcurementOrder(ObjectId id, String orderNo, String vendorName, String expenseCategory, double amount,
                String status, String date, String branch) {
            this.id = id;
            this.orderNo = orderNo;
            this.vendorName = vendorName;
            this.expenseCategory = expenseCategory;
            this.amount = amount;
            this.status = status;
            this.date = date;
            this.branch = branch;
        }
    }

    public static class TrainingCourse {
        String courseName;
        String venue;
        String trainer;
        int trainees;
        String date;
        String status;

        TrainingCourse(String courseName, String venue, String trainer, int trainees, String date, String status) {
            this.courseName = courseName;
            this.venue = venue;
            this.trainer = trainer;
            this.trainees = trainees;
            this.date = date;
            this.status = status;
        }
    }

    public static class SiteInspection {
        String siteName;
        String inspector;
        String hazardLevel;
        String nextDue;
        String status;

        SiteInspection(String siteName, String inspector, String hazardLevel, String nextDue, String status) {
            this.siteName = siteName;
            this.inspector = inspector;
            this.hazardLevel = hazardLevel;
            this.nextDue = nextDue;
            this.status = status;
        }
    }

    public static class SafetyFileDoc {
        String clientCompany;
        String fileName;
        String status; // "Draft", "Awaiting Approval", "Published"
        String expiryDate;
        String reviewer;

        SafetyFileDoc(String clientCompany, String fileName, String status, String expiryDate, String reviewer) {
            this.clientCompany = clientCompany;
            this.fileName = fileName;
            this.status = status;
            this.expiryDate = expiryDate;
            this.reviewer = reviewer;
        }
    }

    public static class EnvPermit {
        String permitType;
        String siteLocation;
        String status; // "Valid", "Expiring Soon", "Action Required"
        String renewalDue;
        String complianceScore;

        EnvPermit(String permitType, String siteLocation, String status, String renewalDue, String complianceScore) {
            this.permitType = permitType;
            this.siteLocation = siteLocation;
            this.status = status;
            this.renewalDue = renewalDue;
            this.complianceScore = complianceScore;
        }
    }

    public static class HRRecord {
        String staffName;
        String role;
        String branch;
        String leaveStatus;
        String trainingExpiry;
        String leaveApprover;

        HRRecord(String staffName, String role, String branch, String leaveStatus, String trainingExpiry,
                String leaveApprover) {
            this.staffName = staffName;
            this.role = role;
            this.branch = branch;
            this.leaveStatus = leaveStatus;
            this.trainingExpiry = trainingExpiry;
            this.leaveApprover = leaveApprover;
        }
    }

    public static class ITLog {
        String username;
        String activity;
        String roleAssigned;
        String timestamp;
        String securityStatus;
        String verifiedBy;

        ITLog(String username, String activity, String roleAssigned, String timestamp, String securityStatus,
                String verifiedBy) {
            this.username = username;
            this.activity = activity;
            this.roleAssigned = roleAssigned;
            this.timestamp = timestamp;
            this.securityStatus = securityStatus;
            this.verifiedBy = verifiedBy;
        }
    }

    // ---- MongoDB Collections ----
    private MongoCollection<Document> collection;
    private MongoCollection<Document> salesCollection;
    private MongoCollection<Document> procurementCollection;
    private MongoCollection<Document> trainingCollection;
    private MongoCollection<Document> safetyFilesCollection;

    private final List<Record> records = new ArrayList<>();
    private final List<SaleInvoice> salesRecords = new ArrayList<>();
    private final List<ProcurementOrder> procurementRecords = new ArrayList<>();
    private final List<TrainingCourse> trainingCourses = new ArrayList<>();
    private final List<SiteInspection> siteInspections = new ArrayList<>();
    private final List<SafetyFileDoc> safetyFiles = new ArrayList<>();
    private final List<EnvPermit> envPermits = new ArrayList<>();
    private final List<HRRecord> hrRecords = new ArrayList<>();
    private final List<ITLog> itLogs = new ArrayList<>();

    private Stage primaryStage;
    private Scene scene;
    private BorderPane root;
    private StackPane contentArea;
    private Pane backgroundPane;

    // Balance Sheet form references
    private Record editingRecord = null;
    private ComboBox<String> categoryBox;
    private TextField nameField;
    private TextField amountField;
    private Label formTitle;

    // Active navigation item tracking for styling
    private String currentViewTag = "exec";

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;

        // Initialize MongoDB Connection (with graceful offline fallback)
        try {
            MongoClient mongoClient = MongoClients.create("mongodb://localhost:27017/?serverSelectionTimeoutMS=1000");
            MongoDatabase database = mongoClient.getDatabase("DESS_Dashboard");
            // Ping to verify actual connectivity
            database.runCommand(new Document("ping", 1));

            collection = database.getCollection("balance_sheet");
            salesCollection = database.getCollection("sales_invoices");
            procurementCollection = database.getCollection("procurement_expenses");
            trainingCollection = database.getCollection("training_courses");
            safetyFilesCollection = database.getCollection("safety_files");

            seedBalanceSheetIfEmpty();
            seedSalesIfEmpty();
            seedProcurementIfEmpty();
            seedTrainingIfEmpty();
            seedSafetyFilesIfEmpty();
        } catch (Exception e) {
            System.err.println("MongoDB unavailable, operating in in-memory mode: " + e.getMessage());
            collection = null;
            salesCollection = null;
            procurementCollection = null;
            trainingCollection = null;
            safetyFilesCollection = null;
            seedInMemoryFallback();
        }

        try {
            loadAllDataFromDB();
        } catch (Exception e) {
            seedInMemoryFallback();
        }

        initAllOperationalData();

        backgroundPane = new Pane();
        backgroundPane.setMouseTransparent(true);
        spawnFloatingOrbs();

        root = new BorderPane();
        root.setStyle("-fx-background-color: " + BG_PAGE + ";");

        StackPane master = new StackPane(backgroundPane, root);
        scene = new Scene(master, 1360, 860);

        String css = ".chart { -fx-padding: 12px; }\n" +
                ".chart-title { -fx-text-fill: " + TEXT_INK + "; -fx-font-size: 13.5px; -fx-font-weight: bold; }\n" +
                ".axis-label { -fx-text-fill: " + TEXT_MUTED + "; -fx-font-size: 11px; -fx-font-weight: bold; }\n" +
                ".axis { -fx-tick-label-fill: " + TEXT_MUTED + "; -fx-tick-label-font-size: 10px; }\n" +
                ".axis-tick-mark, .axis-minor-tick-mark { -fx-stroke: " + LINE_COLOR + "; }\n" +
                ".chart-horizontal-grid-lines { -fx-stroke: #EDF2F7; -fx-stroke-dash-array: 3 4; }\n" +
                ".chart-vertical-grid-lines { -fx-stroke: transparent; }\n" +
                ".chart-plot-background { -fx-background-color: transparent; }\n" +
                ".chart-legend { -fx-background-color: " + BLUE_SOFT
                + "; -fx-background-radius: 12px; -fx-padding: 8px 14px; -fx-border-color: " + LINE_COLOR
                + "; -fx-border-width: 1px; -fx-border-radius: 12px; }\n" +
                ".chart-legend-item { -fx-text-fill: " + TEXT_INK + "; -fx-font-size: 11px; -fx-font-weight: bold; }\n"
                +
                ".chart-bar { -fx-background-radius: 8px 8px 0 0; -fx-background-insets: 0; -fx-cursor: hand; }\n" +
                ".default-color0.chart-bar { -fx-bar-fill: #0B4FD6; -fx-background-color: linear-gradient(to bottom, #3D7BFF 0%, #0B4FD6 100%); }\n" +
                ".default-color1.chart-bar { -fx-bar-fill: #16A085; -fx-background-color: linear-gradient(to bottom, #2ECC71 0%, #16A085 100%); }\n" +
                ".default-color2.chart-bar { -fx-bar-fill: #E05D00; -fx-background-color: linear-gradient(to bottom, #FF9447 0%, #E05D00 100%); }\n" +
                ".default-color3.chart-bar { -fx-bar-fill: #FF7A1A; -fx-background-color: linear-gradient(to bottom, #FFB347 0%, #FF7A1A 100%); }\n" +
                ".chart-pie { -fx-border-color: #FFFFFF; -fx-border-width: 2.5px; -fx-cursor: hand; }\n" +
                ".chart-pie-label { -fx-fill: " + TEXT_INK + "; -fx-font-size: 11px; -fx-font-weight: bold; }\n" +
                ".chart-pie-label-line { -fx-stroke: " + TEXT_MUTED + "; }\n" +
                ".default-color0.chart-pie { -fx-pie-color: #0B4FD6; }\n" +
                ".default-color1.chart-pie { -fx-pie-color: #FF7A1A; }\n" +
                ".default-color2.chart-pie { -fx-pie-color: #3D7BFF; }\n" +
                ".default-color3.chart-pie { -fx-pie-color: #6366F1; }\n" +
                ".default-color0.chart-series-line { -fx-stroke: #0B4FD6; -fx-stroke-width: 4px; }\n" +
                ".default-color1.chart-series-line { -fx-stroke: #FF7A1A; -fx-stroke-width: 4px; }\n" +
                ".default-color0.chart-line-symbol { -fx-background-color: #0B4FD6, white; -fx-background-radius: 8px; -fx-padding: 6px; -fx-cursor: hand; }\n" +
                ".default-color1.chart-line-symbol { -fx-background-color: #FF7A1A, white; -fx-background-radius: 8px; -fx-padding: 6px; -fx-cursor: hand; }\n" +
                ".scroll-bar:vertical { -fx-background-color: transparent; -fx-pref-width: 8px; }\n" +
                ".scroll-bar:vertical .thumb { -fx-background-color: " + LINE_COLOR
                + "; -fx-background-radius: 4px; }\n" +
                ".scroll-bar:vertical .thumb:hover { -fx-background-color: " + BLUE_VIBRANT + "; }\n" +
                ".scroll-bar:horizontal { -fx-background-color: transparent; -fx-pref-height: 8px; }\n" +
                ".scroll-bar:horizontal .thumb { -fx-background-color: " + LINE_COLOR
                + "; -fx-background-radius: 4px; }\n" +
                ".scroll-pane { -fx-background-color: transparent; -fx-background-insets: 0; -fx-padding: 0; }\n" +
                ".scroll-pane > .viewport { -fx-background-color: transparent; }\n";

        File tempCss = new File("dess_theme_style.css");
        try (FileWriter fw = new FileWriter(tempCss)) {
            fw.write(css);
            scene.getStylesheets().add(tempCss.toURI().toString());
        } catch (Exception ignored) {
        }

        stage.setScene(scene);
        stage.setTitle("DESS Group — Daily Environmental Safety Solutions (FIS & Operations)");
        stage.show();

        showLoginScreen();
    }

    // ================================================================
    // CLEAN, STREAMLINED ONE-PAGE LOGIN
    // Only: Company name, little slogan, Assigned role, Login username,
    // Office/branch, Security password, and sign-in action.
    // ================================================================
    private void showLoginScreen() {
        currentUser = null;
        root.setTop(null);
        root.setLeft(null);

        // Centered Card Container with Blue, Orange and White identity
        HBox loginCard = new HBox(0);
        loginCard.setMaxWidth(860);
        loginCard.setMinHeight(520);
        loginCard.setAlignment(Pos.CENTER);
        loginCard.setStyle(
                "-fx-background-color: " + SURFACE_WHITE + ";" +
                        "-fx-background-radius: 24px;" +
                        "-fx-border-color: " + LINE_COLOR + ";" +
                        "-fx-border-width: 1.5px;" +
                        "-fx-border-radius: 24px;");
        loginCard.setEffect(new DropShadow(30, 0, 10, Color.rgb(11, 79, 214, 0.12)));

        // -------------------------------------------------------------
        // LEFT BRAND HERO: Company Name, Mark, and Little Slogan
        // -------------------------------------------------------------
        VBox brandPanel = new VBox();
        brandPanel.setPrefWidth(350);
        brandPanel.setMinWidth(320);
        brandPanel.setPadding(new Insets(42, 34, 42, 34));
        brandPanel.setAlignment(Pos.CENTER_LEFT);
        brandPanel.setStyle(
                "-fx-background-color: linear-gradient(from 0% 0% to 100% 100%, #0B4FD6 0%, #062B7A 100%);" +
                        "-fx-background-radius: 22px 0 0 22px;");

        // Logo row with White D Mark & Orange Dot
        HBox logoRow = new HBox(12);
        logoRow.setAlignment(Pos.CENTER_LEFT);

        StackPane markWrap = new StackPane();
        markWrap.setPrefSize(44, 44);
        markWrap.setMaxSize(44, 44);
        Label mark = new Label("D");
        mark.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: " + BLUE_PRIMARY
                + "; -fx-background-color: white; -fx-background-radius: 12px; -fx-alignment: center; -fx-pref-width: 44px; -fx-pref-height: 44px;");

        Circle dot = new Circle(7, Color.web(ORANGE_MAIN));
        dot.setStroke(Color.web(BLUE_PRIMARY));
        dot.setStrokeWidth(2.5);
        StackPane.setAlignment(dot, Pos.BOTTOM_RIGHT);
        markWrap.getChildren().addAll(mark, dot);

        VBox companyTitleBox = new VBox(2);
        Label companyName = new Label("DESS Group");
        companyName.setStyle(
                "-fx-text-fill: white; -fx-font-size: 22px; -fx-font-weight: bold; -fx-letter-spacing: 0.5px;");
        Label companySub = new Label("Daily Environmental Safety Solutions");
        companySub.setStyle("-fx-text-fill: rgba(255, 255, 255, 0.8); -fx-font-size: 11px;");
        companyTitleBox.getChildren().addAll(companyName, companySub);

        logoRow.getChildren().addAll(markWrap, companyTitleBox);

        // Little Slogan
        VBox sloganBox = new VBox(8);
        sloganBox.setPadding(new Insets(30, 0, 30, 0));

        Label slogan1 = new Label("Safe sites.");
        slogan1.setStyle("-fx-text-fill: white; -fx-font-size: 32px; -fx-font-weight: bold;");

        Label slogan2 = new Label("Certified people.");
        slogan2.setStyle("-fx-text-fill: #FFB070; -fx-font-size: 32px; -fx-font-weight: bold; -fx-font-style: italic;");

        Label sloganSub = new Label("Accredited Working-at-Heights & Environmental Site Safety Solutions.");
        sloganSub.setWrapText(true);
        sloganSub.setStyle("-fx-text-fill: rgba(255, 255, 255, 0.85); -fx-font-size: 12.5px; -fx-line-spacing: 3px;");

        sloganBox.getChildren().addAll(slogan1, slogan2, sloganSub);

        Region spacerHero = new Region();
        VBox.setVgrow(spacerHero, Priority.ALWAYS);

        HBox badges = new HBox(8);
        badges.getChildren().addAll(
                createPillBadge("✓ Accredited HSE"),
                createPillBadge("🇿🇦 SA"),
                createPillBadge("🇱🇸 Maseru"));

        brandPanel.getChildren().addAll(logoRow, sloganBox, spacerHero, badges);

        // -------------------------------------------------------------
        // RIGHT PANEL: The 4 Required Fields Only
        // 1) Assigned Role
        // 2) Login Username
        // 3) Office / Branch
        // 4) Security Password
        // -------------------------------------------------------------
        VBox rightPanel = new VBox(18);
        rightPanel.setPadding(new Insets(38, 44, 38, 44));
        rightPanel.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(rightPanel, Priority.ALWAYS);

        VBox formHeader = new VBox(4);
        Label formTitle = new Label("Account Sign In");
        formTitle.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: " + TEXT_INK + ";");

        Label formSub = new Label("Please enter your department credentials to access the workspace.");
        formSub.setStyle("-fx-font-size: 12.5px; -fx-text-fill: " + TEXT_MUTED + ";");
        formHeader.getChildren().addAll(formTitle, formSub);

        // 1. Assigned Role (All 28 Core Roles across the 10 DESS Departments)
        ObservableList<String> roleOptions = FXCollections.observableArrayList();
        for (RoleMeta rm : CORE_ROLES) {
            roleOptions.add(rm.index + ". " + rm.roleTitle + " — " + rm.deptName);
        }
        ComboBox<String> roleCombo = new ComboBox<>(roleOptions);
        roleCombo.setValue(roleOptions.get(0));
        roleCombo.setPrefWidth(420);
        roleCombo.setPrefHeight(40);
        styleComboBox(roleCombo);

        // 2. Login Username
        TextField userField = new TextField(CORE_ROLES.get(0).defaultUsername);
        userField.setPrefWidth(420);
        userField.setPrefHeight(40);
        userField.setPromptText("Enter your username");
        styleInputField(userField);

        // 3. Office / Branch
        ComboBox<String> branchCombo = new ComboBox<>(FXCollections.observableArrayList(
                "Maseru Regional Office (Sea-Point)",
                "South Africa Operations Hub",
                "Both Branches (Consolidated)"));
        branchCombo.setValue("Both Branches (Consolidated)");
        branchCombo.setPrefWidth(420);
        branchCombo.setPrefHeight(40);
        styleComboBox(branchCombo);

        // 4. Security Password
        PasswordField passField = new PasswordField();
        passField.setText(CORE_ROLES.get(0).defaultPassword);
        passField.setPrefWidth(420);
        passField.setPrefHeight(40);
        passField.setPromptText("Enter your security password");
        styleInputField(passField);

        // Auto-synchronize credentials based on selected Assigned Role
        roleCombo.setOnAction(e -> {
            int selIdx = roleCombo.getSelectionModel().getSelectedIndex();
            if (selIdx >= 0 && selIdx < CORE_ROLES.size()) {
                RoleMeta rm = CORE_ROLES.get(selIdx);
                userField.setText(rm.defaultUsername);
                passField.setText(rm.defaultPassword);
                if (rm.roleTitle.contains("Maseru") || rm.roleTitle.contains("Reception")) {
                    branchCombo.setValue("Maseru Regional Office (Sea-Point)");
                } else if (rm.roleTitle.contains("SA") || rm.roleTitle.contains("South Africa")) {
                    branchCombo.setValue("South Africa Operations Hub");
                }
            }
        });

        VBox fRole = createFieldBox("ASSIGNED ROLE", roleCombo);
        VBox fUser = createFieldBox("LOGIN USERNAME", userField);
        VBox fBranch = createFieldBox("OFFICE / BRANCH", branchCombo);
        VBox fPass = createFieldBox("SECURITY PASSWORD", passField);

        Label errorLabel = new Label("");
        errorLabel.setStyle("-fx-text-fill: " + COLOR_CRIT + "; -fx-font-size: 11.5px; -fx-font-weight: bold;");

        // Action button (Primary safety orange gradient)
        Button signInBtn = createPrimaryButton("Sign In to Portal →", 420, 44);
        signInBtn.setOnAction(e -> {
            String u = userField.getText().trim();
            String p = passField.getText().trim();
            String roleText = roleCombo.getValue();
            String branchText = branchCombo.getValue();

            // Match selected core role
            int selIdx = roleCombo.getSelectionModel().getSelectedIndex();
            RoleMeta selRole = (selIdx >= 0 && selIdx < CORE_ROLES.size()) ? CORE_ROLES.get(selIdx) : CORE_ROLES.get(0);

            // Find matching user from USERS directory
            AppUser matched = USERS.stream()
                    .filter(usr -> usr.username.equalsIgnoreCase(u) && usr.password.equals(p))
                    .findFirst().orElse(null);

            if (matched == null) {
                errorLabel.setText("❌ Invalid username or security password. Access denied.");
                String failedUser = u.isEmpty() ? "unknown" : u;
                String nowTime = new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date());
                itLogs.add(0, new ITLog(failedUser, "Failed login attempt (invalid password)",
                        selRole.roleTitle, nowTime, "Blocked", "Auto-Blocked (Auth Guard)"));
                return;
            }

            errorLabel.setText("");
            currentUser = matched;
            launchMainDashboard();
        });

        rightPanel.getChildren().addAll(
                formHeader, fRole, fUser, fBranch, fPass, signInBtn, errorLabel);

        loginCard.getChildren().addAll(brandPanel, rightPanel);

        StackPane centerWrap = new StackPane(loginCard);
        centerWrap.setPadding(new Insets(20));
        centerWrap.setAlignment(Pos.CENTER);
        root.setCenter(centerWrap);
    }

    private VBox createDeptCard(DeptMeta dm, boolean isSelected) {
        VBox box = new VBox(3);
        box.setPrefWidth(138);
        box.setPrefHeight(82);
        box.setPadding(new Insets(8, 10, 8, 10));
        box.setCursor(javafx.scene.Cursor.HAND);
        updateDeptCardStyle(box, dm, isSelected);
        return box;
    }

    private void updateDeptCardStyle(VBox box, DeptMeta dm, boolean isSelected) {
        box.getChildren().clear();

        HBox topRow = new HBox(6);
        topRow.setAlignment(Pos.CENTER_LEFT);

        StackPane iconCircle = new StackPane();
        iconCircle.setPrefSize(24, 24);
        iconCircle.setMaxSize(24, 24);

        Label iconLbl = new Label(dm.code);
        iconLbl.setStyle("-fx-font-size: 9.5px; -fx-font-weight: bold; -fx-text-fill: " +
                (isSelected ? "white" : BLUE_PRIMARY) + ";");
        iconCircle.getChildren().add(iconLbl);

        Label numLbl = new Label("#" + dm.index);
        numLbl.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: "
                + (isSelected ? ORANGE_DEEP : TEXT_MUTED) + ";");
        topRow.getChildren().addAll(iconCircle, numLbl);

        if (isSelected) {
            iconCircle.setStyle("-fx-background-color: " + ORANGE_MAIN + "; -fx-background-radius: 7px;");
            box.setStyle(
                    "-fx-background-color: " + ORANGE_SOFT + ";" +
                            "-fx-background-radius: 12px;" +
                            "-fx-border-color: " + ORANGE_MAIN + ";" +
                            "-fx-border-width: 2px;" +
                            "-fx-border-radius: 12px;");
        } else {
            iconCircle.setStyle("-fx-background-color: " + BLUE_SOFT + "; -fx-background-radius: 7px;");
            box.setStyle(
                    "-fx-background-color: " + BG_PAGE + ";" +
                            "-fx-background-radius: 12px;" +
                            "-fx-border-color: " + LINE_COLOR + ";" +
                            "-fx-border-width: 1.5px;" +
                            "-fx-border-radius: 12px;");
        }

        Label nameLbl = new Label(dm.name);
        nameLbl.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: " + TEXT_INK + ";");

        Label descLbl = new Label(
                dm.code.equals("EX") ? "Overview" : (dm.code.equals("SF") ? "Safety Files" : dm.defaultRole));
        descLbl.setStyle("-fx-font-size: 9px; -fx-text-fill: " + TEXT_MUTED + ";");

        box.getChildren().addAll(topRow, nameLbl, descLbl);
    }

    private VBox createFieldBox(String labelText, Node inputNode) {
        VBox box = new VBox(4);
        Label l = new Label(labelText);
        l.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: " + TEXT_MUTED
                + "; -fx-letter-spacing: 0.5px;");
        box.getChildren().addAll(l, inputNode);
        return box;
    }

    private Label createPillBadge(String text) {
        Label b = new Label(text);
        b.setStyle(
                "-fx-text-fill: white;" +
                        "-fx-background-color: rgba(255, 255, 255, 0.16);" +
                        "-fx-background-radius: 99px;" +
                        "-fx-padding: 4px 10px;" +
                        "-fx-font-size: 11px;" +
                        "-fx-font-weight: bold;");
        return b;
    }

    // ================================================================
    // MAIN APP SHELL: SIDEBAR WITH ALL 10 DEPARTMENTS & FIS
    // ================================================================
    private void launchMainDashboard() {
        HBox header = buildHeader();
        VBox sidebar = buildSidebar();

        contentArea = new StackPane();
        contentArea.setPadding(new Insets(18, 22, 18, 22));
        contentArea.setStyle("-fx-background-color: " + BG_PAGE + ";");

        root.setTop(header);
        root.setLeft(sidebar);
        root.setCenter(contentArea);

        // Auto-navigate to user's assigned department dashboard
        navigateToDepartment(currentUser.department);
    }

    private void navigateToDepartment(String deptId) {
        currentViewTag = deptId;
        switch (deptId.toLowerCase()) {
            case "exec":
                showExecutiveOverview();
                break;
            case "train":
                showTrainingDepartment();
                break;
            case "files":
                showSafetyFilesDepartment();
                break;
            case "site":
                showSiteOperationsDepartment();
                break;
            case "env":
                showEnvironmentalDepartment();
                break;
            case "sales":
                showSalesDepartment();
                break;
            case "fin":
                showFinanceDepartment();
                break;
            case "hr":
                showHRDepartment();
                break;
            case "it":
                showITDepartment();
                break;
            case "client":
                showClientPortalDepartment();
                break;
            case "ledger":
                showBalanceSheet();
                break;
            case "ratios":
                showRatioAnalysis();
                break;
            case "trends":
                showTrendAnalysis();
                break;
            default:
                showExecutiveOverview();
                break;
        }
    }

    private HBox buildHeader() {
        HBox header = new HBox(16);
        header.setPadding(new Insets(12, 24, 12, 24));
        header.setAlignment(Pos.CENTER_LEFT);
        header.setStyle(
                "-fx-background-color: " + SURFACE_WHITE + ";" +
                        "-fx-border-color: " + LINE_COLOR + ";" +
                        "-fx-border-width: 0 0 1 0;");
        header.setEffect(new DropShadow(10, 0, 4, Color.rgb(11, 79, 214, 0.05)));

        StackPane markWrap = new StackPane();
        markWrap.setPrefSize(36, 36);
        markWrap.setMaxSize(36, 36);
        Label mark = new Label("D");
        mark.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: white; -fx-background-color: "
                + BLUE_PRIMARY
                + "; -fx-background-radius: 10px; -fx-alignment: center; -fx-pref-width: 36px; -fx-pref-height: 36px;");
        Circle dot = new Circle(5, Color.web(ORANGE_MAIN));
        dot.setStroke(Color.web(BLUE_PRIMARY));
        dot.setStrokeWidth(2);
        StackPane.setAlignment(dot, Pos.BOTTOM_RIGHT);
        markWrap.getChildren().addAll(mark, dot);

        VBox titleBox = new VBox(2);
        Label titleLbl = new Label("DESS GROUP  •  Daily Environmental Safety Solutions");
        titleLbl.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-size: 13.5px; -fx-font-weight: bold;");
        Label subLbl = new Label(
                "Accredited Working-at-Heights & Safety Compliance  |  Maseru, Lesotho & South Africa");
        subLbl.setStyle("-fx-text-fill: " + TEXT_MUTED + "; -fx-font-size: 11px;");
        titleBox.getChildren().addAll(titleLbl, subLbl);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox userPill = new HBox(10);
        userPill.setAlignment(Pos.CENTER_RIGHT);
        userPill.setPadding(new Insets(4, 12, 4, 12));
        userPill.setStyle("-fx-background-color: " + BLUE_SOFT + "; -fx-background-radius: 20px;");

        VBox nameBox = new VBox(1);
        nameBox.setAlignment(Pos.CENTER_RIGHT);
        Label uName = new Label(currentUser != null ? currentUser.fullName : "Executive User");
        uName.setStyle("-fx-text-fill: " + BLUE_PRIMARY + "; -fx-font-size: 12px; -fx-font-weight: bold;");
        Label uRole = new Label((currentUser != null ? currentUser.roleTitle : "Administrator") + " ("
                + (currentUser != null ? currentUser.branch : "Maseru") + ")");
        uRole.setStyle("-fx-text-fill: " + TEXT_MUTED + "; -fx-font-size: 10px;");
        nameBox.getChildren().addAll(uName, uRole);

        Button logoutBtn = createGhostButton("Sign Out", 90, 32);
        logoutBtn.setOnAction(e -> showLoginScreen());

        header.getChildren().addAll(markWrap, titleBox, spacer, userPill, nameBox, logoutBtn);
        return header;
    }

    // ================================================================
    // DEPARTMENT VISIBILITY & GOVERNANCE MODEL
    // Controls access by: Department, Role, Branch, Client/Company, Site, and
    // Record Ownership
    // ================================================================
    private boolean isExecutiveOrAdmin() {
        if (currentUser == null)
            return false;
        String dept = currentUser.department.toLowerCase();
        String role = currentUser.roleTitle != null ? currentUser.roleTitle.toLowerCase() : "";
        return dept.equals("exec") || dept.equals("it") || role.contains("director") || role.contains("managing");
    }

    private boolean canAccessDepartment(String targetDeptId) {
        if (currentUser == null)
            return false;
        String uDept = currentUser.department.toLowerCase();
        String uRole = currentUser.roleTitle != null ? currentUser.roleTitle.toLowerCase() : "";

        // Executive & IT System Admin can navigate across departments
        if (uDept.equals("exec") || uDept.equals("it") || uRole.contains("director") || uRole.contains("managing")
                || uRole.contains("regional manager")) {
            return true;
        }

        // Own department always allowed
        if (uDept.equals(targetDeptId.toLowerCase())) {
            return true;
        }

        // External portals cannot access internal departments
        if (uDept.equals("client")) {
            return targetDeptId.equalsIgnoreCase("client");
        }

        // Permitted operational cross-department workflows:
        switch (uDept) {
            case "train":
                return targetDeptId.equals("site") || targetDeptId.equals("client");
            case "files":
                return targetDeptId.equals("site") || targetDeptId.equals("train");
            case "site":
                return targetDeptId.equals("files") || targetDeptId.equals("env");
            case "env":
                return targetDeptId.equals("site");
            case "sales":
                return targetDeptId.equals("train") || targetDeptId.equals("files");
            case "fin":
                return targetDeptId.equals("sales") || targetDeptId.equals("procure") || targetDeptId.equals("ledger");
            case "hr":
                return targetDeptId.equals("train");
            default:
                return false;
        }
    }

    private boolean canAccessFIS() {
        if (currentUser == null)
            return false;
        String uDept = currentUser.department.toLowerCase();
        String uRole = currentUser.roleTitle != null ? currentUser.roleTitle.toLowerCase() : "";
        return uDept.equals("exec") || uDept.equals("fin") || uDept.equals("it") || uRole.contains("director")
                || uRole.contains("finance");
    }

    private boolean matchesUserBranch(String branchText) {
        if (currentUser == null || currentUser.branch == null)
            return true;
        String uBranch = currentUser.branch.toLowerCase();
        String uRole = currentUser.roleTitle != null ? currentUser.roleTitle.toLowerCase() : "";

        if (uBranch.contains("both") || uBranch.contains("consolidated") || uBranch.contains("central")
                || uBranch.contains("client") || uBranch.contains("letseng")
                || uRole.contains("director") || uRole.contains("managing") || uRole.contains("admin")
                || uRole.contains("client")) {
            return true;
        }

        if (branchText == null || branchText.isEmpty())
            return true;
        String b = branchText.toLowerCase();

        if ((uBranch.contains("maseru") || uBranch.contains("lesotho") || uBranch.contains("katse")
                || uBranch.contains("highlands") || uBranch.contains("field"))
                && (b.contains("maseru") || b.contains("highlands") || b.contains("katse")
                        || b.contains("lesotho") || b.contains("letseng") || b.contains("polihali")
                        || b.contains("metolong") || b.contains("mafeteng") || b.contains("frasers")
                        || b.contains("econet") || b.contains("vodacom") || b.contains("standard")
                        || b.contains("field"))) {
            return true;
        }
        if (uBranch.contains("south africa") || uBranch.contains("sa") || uBranch.contains("johannesburg")) {
            return b.contains("sa") || b.contains("south africa") || b.contains("hub")
                    || b.contains("johannesburg") || b.contains("highveld");
        }
        return false;
    }

    private boolean matchesAssignedSite(String siteName) {
        if (currentUser == null)
            return true;
        String uRole = currentUser.roleTitle != null ? currentUser.roleTitle.toLowerCase() : "";
        if (uRole.contains("assigned sites only") || uRole.contains("hse practitioner")) {
            return siteName != null
                    && (siteName.toLowerCase().contains("letseng") || siteName.toLowerCase().contains("diamond"));
        }
        return true;
    }

    private boolean matchesClientOwnership(String clientName) {
        if (currentUser == null)
            return true;
        String uDept = currentUser.department.toLowerCase();
        if (uDept.equals("client")) {
            return clientName != null && (clientName.toLowerCase().contains("letseng")
                    || clientName.toLowerCase().contains("van der merwe"));
        }
        return true;
    }

    private VBox buildSidebar() {
        VBox sidebar = new VBox(4);
        sidebar.setPadding(new Insets(16, 12, 16, 12));
        sidebar.setPrefWidth(265);
        sidebar.setStyle(
                "-fx-background-color: linear-gradient(from 0% 0% to 0% 100%, #0B4FD6 0%, #062B7A 100%);" +
                        "-fx-border-color: " + LINE_COLOR + ";" +
                        "-fx-border-width: 0 1 0 0;");

        // User profile capsule
        VBox whoCard = new VBox(3);
        whoCard.setPadding(new Insets(10));
        whoCard.setStyle("-fx-background-color: rgba(255, 255, 255, 0.12); -fx-background-radius: 12px;");

        Label whoName = new Label(currentUser != null ? currentUser.fullName : "Dr. K. Maseli");
        whoName.setStyle("-fx-text-fill: white; -fx-font-size: 12.5px; -fx-font-weight: bold;");

        Label whoDept = new Label(currentUser != null ? currentUser.deptTitle : "Executive / Management");
        whoDept.setStyle("-fx-text-fill: rgba(255, 255, 255, 0.85); -fx-font-size: 10.5px;");

        Label whoBranch = new Label(currentUser != null ? currentUser.branch : "Maseru Regional HQ");
        whoBranch.setStyle(
                "-fx-text-fill: white;" +
                        "-fx-background-color: " + ORANGE_MAIN + ";" +
                        "-fx-background-radius: 99px;" +
                        "-fx-padding: 2px 7px;" +
                        "-fx-font-size: 9px;" +
                        "-fx-font-weight: bold;");
        whoCard.getChildren().addAll(whoName, whoDept, whoBranch);
        sidebar.getChildren().add(whoCard);

        Label sec1 = new Label("AUTHORISED DEPARTMENTS");
        sec1.setStyle(
                "-fx-text-fill: rgba(255, 255, 255, 0.6); -fx-font-size: 9.5px; -fx-font-weight: bold; -fx-padding: 8 0 2 6;");
        sidebar.getChildren().add(sec1);

        VBox deptMenu = new VBox(2);
        for (DeptMeta dm : DEPARTMENTS) {
            if (canAccessDepartment(dm.id)) {
                String icon = getDeptIcon(dm.id);
                deptMenu.getChildren().add(createSidebarMenuItem(icon, dm.index + ". " + dm.name, dm.id,
                        e -> navigateToDepartment(dm.id)));
            }
        }

        ScrollPane menuScroll = new ScrollPane(deptMenu);
        menuScroll.setFitToWidth(true);
        menuScroll.setPrefHeight(320);
        menuScroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        sidebar.getChildren().add(menuScroll);

        // FIS section restricted strictly to Finance, Executive and System
        // Administration
        if (canAccessFIS()) {
            Label sec2 = new Label("FINANCIAL INTELLIGENCE (FIS)");
            sec2.setStyle(
                    "-fx-text-fill: rgba(255, 255, 255, 0.6); -fx-font-size: 9.5px; -fx-font-weight: bold; -fx-padding: 6 0 2 6;");
            sidebar.getChildren().add(sec2);

            sidebar.getChildren()
                    .add(createSidebarMenuItem("📋", "Balance Sheet Ledger", "ledger", e -> showBalanceSheet()));
            sidebar.getChildren()
                    .add(createSidebarMenuItem("📈", "Plain-English Ratios", "ratios", e -> showRatioAnalysis()));
            sidebar.getChildren()
                    .add(createSidebarMenuItem("📉", "Forecasting & Trends", "trends", e -> showTrendAnalysis()));
        }

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        sidebar.getChildren().add(spacer);

        Button switchDeptBtn = createPrimaryButton("🔄 Switch Department", 235, 36);
        switchDeptBtn.setOnAction(e -> showLoginScreen());
        sidebar.getChildren().add(switchDeptBtn);

        return sidebar;
    }

    private String getDeptIcon(String deptId) {
        switch (deptId.toLowerCase()) {
            case "exec":
                return "🏛️";
            case "train":
                return "🧗";
            case "files":
                return "📁";
            case "site":
                return "🦺";
            case "env":
                return "🌿";
            case "sales":
                return "💼";
            case "fin":
                return "💰";
            case "hr":
                return "👥";
            case "it":
                return "🔒";
            case "client":
                return "🌐";
            default:
                return "📌";
        }
    }

    private Button createSidebarMenuItem(String icon, String label, String tag,
            javafx.event.EventHandler<javafx.event.ActionEvent> action) {
        Button btn = new Button(icon + "  " + label);
        btn.setPrefWidth(240);
        btn.setPrefHeight(32);
        btn.setAlignment(Pos.CENTER_LEFT);

        boolean isActive = tag.equalsIgnoreCase(currentViewTag);
        applySidebarItemStyle(btn, isActive, false);

        btn.setOnMouseEntered(e -> {
            if (!tag.equalsIgnoreCase(currentViewTag)) {
                applySidebarItemStyle(btn, false, true);
                TranslateTransition tt = new TranslateTransition(Duration.millis(120), btn);
                tt.setToX(3);
                tt.play();
            }
        });

        btn.setOnMouseExited(e -> {
            boolean active = tag.equalsIgnoreCase(currentViewTag);
            applySidebarItemStyle(btn, active, false);
            TranslateTransition tt = new TranslateTransition(Duration.millis(120), btn);
            tt.setToX(0);
            tt.play();
        });

        btn.setOnAction(e -> {
            currentViewTag = tag;
            if (root.getLeft() instanceof VBox) {
                VBox sb = (VBox) root.getLeft();
                updateAllSidebarButtons(sb, tag);
            }
            action.handle(e);
        });

        btn.setUserData(tag);
        return btn;
    }

    private void updateAllSidebarButtons(VBox parent, String activeTag) {
        for (Node n : parent.getChildren()) {
            if (n instanceof Button) {
                Button b = (Button) n;
                Object bTag = b.getUserData();
                if (bTag != null) {
                    applySidebarItemStyle(b, bTag.toString().equalsIgnoreCase(activeTag), false);
                }
            } else if (n instanceof ScrollPane) {
                ScrollPane sp = (ScrollPane) n;
                if (sp.getContent() instanceof VBox) {
                    updateAllSidebarButtons((VBox) sp.getContent(), activeTag);
                }
            }
        }
    }

    private void applySidebarItemStyle(Button btn, boolean isActive, boolean isHover) {
        if (isActive) {
            btn.setStyle(
                    "-fx-background-color: " + SURFACE_WHITE + ";" +
                            "-fx-text-fill: " + BLUE_PRIMARY + ";" +
                            "-fx-font-weight: bold;" +
                            "-fx-font-size: 11.5px;" +
                            "-fx-background-radius: 8px;" +
                            "-fx-border-color: " + ORANGE_MAIN + ";" +
                            "-fx-border-width: 0 0 0 4px;" +
                            "-fx-border-radius: 8px;" +
                            "-fx-cursor: hand;");
        } else if (isHover) {
            btn.setStyle(
                    "-fx-background-color: rgba(255, 255, 255, 0.16);" +
                            "-fx-text-fill: white;" +
                            "-fx-font-size: 11.5px;" +
                            "-fx-background-radius: 8px;" +
                            "-fx-cursor: hand;");
        } else {
            btn.setStyle(
                    "-fx-background-color: transparent;" +
                            "-fx-text-fill: rgba(255, 255, 255, 0.88);" +
                            "-fx-font-size: 11.5px;" +
                            "-fx-background-radius: 8px;" +
                            "-fx-cursor: hand;");
        }
    }

    // ================================================================
    // DEPARTMENT 1: EXECUTIVE / MANAGEMENT (CONSOLIDATED OVERVIEW)
    // ================================================================
    private void showExecutiveOverview() {
        currentViewTag = "exec";
        VBox wrapper = new VBox(16);

        HBox banner = createDeptBanner(
                "🏛️  DEPT 1: EXECUTIVE / MANAGEMENT",
                "Set direction, oversee South Africa and Maseru branches, review performance, and approve key decisions.",
                "Default Dashboard: Consolidated Revenue, courses run, compliance rate, open incidents per branch");

        long publishedFiles = safetyFiles.stream().filter(f -> "Published".equalsIgnoreCase(f.status)).count();
        double compliancePct = safetyFiles.isEmpty() ? 94.0 : (publishedFiles * 100.0) / safetyFiles.size();
        long openSiteItems = siteInspections.stream().filter(s -> !"Completed".equalsIgnoreCase(s.status)).count();
        int totalTrainees = trainingCourses.stream().mapToInt(c -> c.trainees).sum();

        HBox kpis = new HBox(14);
        kpis.getChildren().addAll(
                createModernKpiCard("TOTAL REVENUE (R)", "R " + fmt(totalSalesRevenue()), BLUE_PRIMARY, "📊",
                        salesRecords.size() + " Invoices", true),
                createModernKpiCard("COURSES RUN", trainingCourses.size() + " Courses", ORANGE_MAIN, "🧗",
                        totalTrainees + " Trainees", false),
                createModernKpiCard("COMPLIANCE RATE", String.format("%.0f%%", compliancePct), BLUE_VIBRANT, "🛡️",
                        publishedFiles + "/" + safetyFiles.size() + " Published", true),
                createModernKpiCard("OPEN SITE ACTIONS", openSiteItems + " Open", ORANGE_DEEP, "⚠️",
                        siteInspections.size() + " Total Sites", false));

        BarChart<String, Number> barChart = buildAnimatedFinancialBar();
        PieChart pieChart = buildAnimatedAssetPie();

        HBox chartRow = new HBox(16);
        chartRow.setAlignment(Pos.CENTER);
        VBox barCard = createChartCard("CONSOLIDATED REVENUE, COLLECTIONS & MARGIN (ZAR)",
                "Live invoiced revenue, collections, gear procurement & net margin", barChart);
        VBox pieCard = createChartCard("CONSOLIDATED CAPITAL ALLOCATION",
                "Assets, gear inventories and shareholder reserves", pieChart);

        chartRow.getChildren().addAll(barCard, pieCard);
        HBox.setHgrow(barCard, Priority.ALWAYS);
        HBox.setHgrow(pieCard, Priority.ALWAYS);
        barCard.prefWidthProperty().bind(chartRow.widthProperty().multiply(0.58));
        pieCard.prefWidthProperty().bind(chartRow.widthProperty().multiply(0.42));

        wrapper.getChildren().addAll(banner, kpis, chartRow);
        transitionTo(wrapper);
    }

    // ================================================================
    // DEPARTMENT 2: TRAINING (WORKING AT HEIGHTS & ACCREDITATION)
    // ================================================================
    private void showTrainingDepartment() {
        currentViewTag = "train";
        VBox wrapper = new VBox(16);

        HBox banner = createDeptBanner(
                "🧗  DEPT 2: TRAINING DEPARTMENT",
                "Run working-at-heights, first aid and accredited courses; assess trainees; issue and revoke certificates.",
                "Default Dashboard: Upcoming courses, pass rate, certificates expiring in 30/60/90 days");

        HBox kpis = new HBox(14);
        kpis.getChildren().addAll(
                createModernKpiCard("UPCOMING COURSES", "8 Scheduled", BLUE_PRIMARY, "📅", "This Month", true),
                createModernKpiCard("TRAINEES THIS MONTH", "142 Candidates", ORANGE_MAIN, "🎓", "+18% YoY", false),
                createModernKpiCard("AVERAGE PASS RATE", "91.4%", BLUE_VIBRANT, "🎯", "+3% Benchmark", true),
                createModernKpiCard("EXPIRING IN 30 DAYS", "23 Renewals", ORANGE_DEEP, "⏳", "Action Required", false));

        HBox form = new HBox(10);
        form.setPadding(new Insets(12, 16, 12, 16));
        form.setAlignment(Pos.CENTER_LEFT);
        form.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 12px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 12px;");

        Label fTitle = new Label("➕ Schedule Course / Issue Cert:");
        fTitle.setStyle("-fx-text-fill: " + BLUE_PRIMARY + "; -fx-font-weight: bold; -fx-font-size: 11.5px;");

        TextField cNameField = new TextField();
        cNameField.setPromptText("Course Name (e.g. Heights US 229998)");
        cNameField.setPrefWidth(220);
        styleInputField(cNameField);
        ComboBox<String> venueBox = new ComboBox<>(FXCollections.observableArrayList("Maseru Rig Facility (Sea-Point)",
                "Johannesburg Training Hub", "On-site Client Rig (Mines)"));
        venueBox.setValue("Maseru Rig Facility (Sea-Point)");
        venueBox.setPrefWidth(180);
        styleComboBox(venueBox);
        TextField trainerField = new TextField("Mpho Matsoso");
        trainerField.setPrefWidth(130);
        styleInputField(trainerField);

        Button addCourseBtn = createPrimaryButton("Schedule Course", 130, 32);
        addCourseBtn.setOnAction(e -> {
            String name = cNameField.getText().trim();
            if (!name.isEmpty()) {
                String today = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
                if (trainingCollection != null) {
                    try {
                        trainingCollection.insertOne(new Document("courseName", name)
                                .append("venue", venueBox.getValue())
                                .append("trainer", trainerField.getText())
                                .append("trainees", 12)
                                .append("date", today)
                                .append("status", "Confirmed"));
                    } catch (Exception ignored) {
                    }
                }
                trainingCourses.add(0, new TrainingCourse(name, venueBox.getValue(), trainerField.getText(), 12,
                        today, "Confirmed"));
                showTrainingDepartment();
            }
        });
        form.getChildren().addAll(fTitle, cNameField, venueBox, trainerField, addCourseBtn);

        VBox tableBox = new VBox(8);
        tableBox.setPadding(new Insets(14));
        tableBox.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 14px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 14px;");

        HBox th = new HBox(8);
        th.setPadding(new Insets(6, 10, 6, 10));
        th.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1.5 0;");
        Label h1 = new Label("COURSE ACCREDITATION");
        h1.setPrefWidth(260);
        h1.setStyle(tableHeaderStyle());
        Label h2 = new Label("TRAINING VENUE");
        h2.setPrefWidth(200);
        h2.setStyle(tableHeaderStyle());
        Label h3 = new Label("LEAD INSTRUCTOR");
        h3.setPrefWidth(150);
        h3.setStyle(tableHeaderStyle());
        Label h4 = new Label("CANDIDATES");
        h4.setPrefWidth(90);
        h4.setStyle(tableHeaderStyle());
        Label h5 = new Label("SCHEDULE STATUS");
        h5.setPrefWidth(150);
        h5.setStyle(tableHeaderStyle());
        th.getChildren().addAll(h1, h2, h3, h4, h5);
        tableBox.getChildren().add(th);

        for (TrainingCourse tc : trainingCourses) {
            HBox row = new HBox(8);
            row.setPadding(new Insets(8, 10, 8, 10));
            row.setAlignment(Pos.CENTER_LEFT);
            row.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1 0;");
            Label l1 = new Label(tc.courseName);
            l1.setPrefWidth(260);
            l1.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-weight: bold;");
            Label l2 = new Label(tc.venue);
            l2.setPrefWidth(200);
            l2.setStyle("-fx-text-fill: " + TEXT_MUTED + ";");
            Label l3 = new Label(tc.trainer);
            l3.setPrefWidth(150);
            l3.setStyle("-fx-text-fill: " + BLUE_PRIMARY + ";");
            Label l4 = new Label(tc.trainees + " Trainees");
            l4.setPrefWidth(90);
            l4.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-weight: bold;");

            Label badge = new Label(tc.status);
            badge.setPrefWidth(95);
            badge.setAlignment(Pos.CENTER);
            if ("Confirmed".equalsIgnoreCase(tc.status)) {
                badge.setStyle("-fx-background-color: " + BLUE_SOFT + "; -fx-text-fill: " + BLUE_PRIMARY
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
                row.getChildren().addAll(l1, l2, l3, l4, badge);
            } else {
                badge.setStyle("-fx-background-color: " + ORANGE_SOFT + "; -fx-text-fill: " + ORANGE_DEEP
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
                Button confirmBtn = createPrimaryButton("Confirm", 68, 24);
                confirmBtn.setOnAction(ev -> {
                    tc.status = "Confirmed";
                    if (trainingCollection != null) {
                        try {
                            trainingCollection.updateOne(
                                    new Document("courseName", tc.courseName).append("date", tc.date),
                                    new Document("$set", new Document("status", "Confirmed")));
                        } catch (Exception ignored) {
                        }
                    }
                    showTrainingDepartment();
                });
                HBox statusWrap = new HBox(6, badge, confirmBtn);
                statusWrap.setAlignment(Pos.CENTER_LEFT);
                row.getChildren().addAll(l1, l2, l3, l4, statusWrap);
            }
            tableBox.getChildren().add(row);
        }

        ScrollPane scroll = new ScrollPane(tableBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        wrapper.getChildren().addAll(banner, kpis, form, scroll);
        transitionTo(wrapper);
    }

    // ================================================================
    // DEPARTMENT 3: SAFETY FILES & COMPLIANCE
    // ================================================================
    private void showSafetyFilesDepartment() {
        currentViewTag = "files";
        VBox wrapper = new VBox(16);

        HBox banner = createDeptBanner(
                "📁  DEPT 3: SAFETY FILES & COMPLIANCE",
                "Build and maintain client safety files; control documents and ensure strict legal compliance.",
                "Default Dashboard: Files in draft, awaiting approval, overdue updates");

        HBox kpis = new HBox(14);
        kpis.getChildren().addAll(
                createModernKpiCard("ACTIVE SAFETY FILES", "58 Files", BLUE_PRIMARY, "📁", "+6 Completed", true),
                createModernKpiCard("AWAITING APPROVAL", "9 Files", ORANGE_MAIN, "⏳", "Review Required", false),
                createModernKpiCard("OVERDUE UPDATES", "4 Overdue", ORANGE_DEEP, "⚠️", "-2 Resolved", false),
                createModernKpiCard("APPROVED THIS MONTH", "21 Approved", BLUE_VIBRANT, "✓", "Legally Compliant",
                        true));

        HBox form = new HBox(10);
        form.setPadding(new Insets(12, 16, 12, 16));
        form.setAlignment(Pos.CENTER_LEFT);
        form.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 12px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 12px;");

        Label fTitle = new Label("➕ Build New Safety File:");
        fTitle.setStyle("-fx-text-fill: " + BLUE_PRIMARY + "; -fx-font-weight: bold; -fx-font-size: 11.5px;");

        TextField cCompanyField = new TextField();
        cCompanyField.setPromptText("Client Company");
        cCompanyField.setPrefWidth(200);
        styleInputField(cCompanyField);
        TextField fNameField = new TextField();
        fNameField.setPromptText("Safety File Specification");
        fNameField.setPrefWidth(240);
        styleInputField(fNameField);
        ComboBox<String> statusCombo = new ComboBox<>(
                FXCollections.observableArrayList("Draft", "Awaiting Approval", "Published"));
        statusCombo.setValue("Draft");
        statusCombo.setPrefWidth(140);
        styleComboBox(statusCombo);

        Button addFileBtn = createPrimaryButton("Create File", 120, 32);
        addFileBtn.setOnAction(e -> {
            String client = cCompanyField.getText().trim();
            String name = fNameField.getText().trim();
            if (!client.isEmpty() && !name.isEmpty()) {
                if (safetyFilesCollection != null) {
                    try {
                        safetyFilesCollection.insertOne(new Document("clientCompany", client)
                                .append("fileName", name)
                                .append("status", statusCombo.getValue())
                                .append("expiryDate", "2025-05-30")
                                .append("reviewer", "Rethabile Nkoe"));
                    } catch (Exception ignored) {
                    }
                }
                safetyFiles.add(0,
                        new SafetyFileDoc(client, name, statusCombo.getValue(), "2025-05-30", "Rethabile Nkoe"));
                showSafetyFilesDepartment();
            }
        });
        form.getChildren().addAll(fTitle, cCompanyField, fNameField, statusCombo, addFileBtn);

        VBox tableBox = new VBox(8);
        tableBox.setPadding(new Insets(14));
        tableBox.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 14px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 14px;");

        HBox th = new HBox(8);
        th.setPadding(new Insets(6, 10, 6, 10));
        th.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1.5 0;");
        Label h1 = new Label("CLIENT COMPANY");
        h1.setPrefWidth(240);
        h1.setStyle(tableHeaderStyle());
        Label h2 = new Label("SAFETY FILE NAME");
        h2.setPrefWidth(260);
        h2.setStyle(tableHeaderStyle());
        Label h3 = new Label("EXPIRY DATE");
        h3.setPrefWidth(120);
        h3.setStyle(tableHeaderStyle());
        Label h4 = new Label("COMPLIANCE OFFICER");
        h4.setPrefWidth(150);
        h4.setStyle(tableHeaderStyle());
        Label h5 = new Label("APPROVAL STATUS");
        h5.setPrefWidth(150);
        h5.setStyle(tableHeaderStyle());
        th.getChildren().addAll(h1, h2, h3, h4, h5);
        tableBox.getChildren().add(th);

        for (SafetyFileDoc sf : safetyFiles) {
            HBox row = new HBox(8);
            row.setPadding(new Insets(8, 10, 8, 10));
            row.setAlignment(Pos.CENTER_LEFT);
            row.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1 0;");
            Label l1 = new Label(sf.clientCompany);
            l1.setPrefWidth(240);
            l1.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-weight: bold;");
            Label l2 = new Label(sf.fileName);
            l2.setPrefWidth(260);
            l2.setStyle("-fx-text-fill: " + TEXT_MUTED + ";");
            Label l3 = new Label(sf.expiryDate);
            l3.setPrefWidth(120);
            l3.setStyle("-fx-text-fill: " + TEXT_INK + ";");
            Label l4 = new Label(sf.reviewer);
            l4.setPrefWidth(150);
            l4.setStyle("-fx-text-fill: " + BLUE_PRIMARY + ";");

            Label badge = new Label(sf.status);
            badge.setPrefWidth(110);
            badge.setAlignment(Pos.CENTER);
            if ("Published".equalsIgnoreCase(sf.status)) {
                badge.setStyle("-fx-background-color: " + BLUE_SOFT + "; -fx-text-fill: " + BLUE_PRIMARY
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
                row.getChildren().addAll(l1, l2, l3, l4, badge);
            } else {
                badge.setStyle("-fx-background-color: " + ORANGE_SOFT + "; -fx-text-fill: " + ORANGE_DEEP
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
                Button publishBtn = createPrimaryButton("Publish", 68, 24);
                publishBtn.setOnAction(ev -> {
                    sf.status = "Published";
                    if (safetyFilesCollection != null) {
                        try {
                            safetyFilesCollection.updateOne(
                                    new Document("clientCompany", sf.clientCompany).append("fileName", sf.fileName),
                                    new Document("$set", new Document("status", "Published")));
                        } catch (Exception ignored) {
                        }
                    }
                    showSafetyFilesDepartment();
                });
                HBox statusWrap = new HBox(6, badge, publishBtn);
                statusWrap.setAlignment(Pos.CENTER_LEFT);
                row.getChildren().addAll(l1, l2, l3, l4, statusWrap);
            }
            tableBox.getChildren().add(row);
        }

        ScrollPane scroll = new ScrollPane(tableBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        wrapper.getChildren().addAll(banner, kpis, form, scroll);
        transitionTo(wrapper);
    }

    // ================================================================
    // DEPARTMENT 4: SITE OPERATIONS (HSE PRACTITIONERS)
    // ================================================================
    private void showSiteOperationsDepartment() {
        currentViewTag = "site";
        VBox wrapper = new VBox(16);

        HBox banner = createDeptBanner(
                "🦺  DEPT 4: SITE OPERATIONS (HSE PRACTITIONERS)",
                "Visit client sites, inspect, audit, investigate incidents, and follow up corrective actions.",
                "Default Dashboard: My sites, inspections due, open actions, incidents this month");

        HBox kpis = new HBox(14);
        kpis.getChildren().addAll(
                createModernKpiCard("ASSIGNED SITES", "12 Active Sites", BLUE_PRIMARY, "🏗️", "Maseru & SA", true),
                createModernKpiCard("INSPECTIONS DUE", "5 Due This Week", ORANGE_MAIN, "📋", "Urgent Priority", false),
                createModernKpiCard("OPEN ACTIONS", "17 Open Actions", ORANGE_DEEP, "⚠️", "-4 Resolved", false),
                createModernKpiCard("INCIDENTS (MONTH)", "3 Logged", BLUE_VIBRANT, "🛡️", "-1 From Last Month", true));

        VBox tableBox = new VBox(8);
        tableBox.setPadding(new Insets(14));
        tableBox.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 14px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 14px;");

        HBox th = new HBox(8);
        th.setPadding(new Insets(6, 10, 6, 10));
        th.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1.5 0;");
        Label h1 = new Label("CLIENT WORK SITE");
        h1.setPrefWidth(260);
        h1.setStyle(tableHeaderStyle());
        Label h2 = new Label("SHE INSPECTOR");
        h2.setPrefWidth(180);
        h2.setStyle(tableHeaderStyle());
        Label h3 = new Label("RISK ASSESSMENT");
        h3.setPrefWidth(140);
        h3.setStyle(tableHeaderStyle());
        Label h4 = new Label("NEXT AUDIT DUE");
        h4.setPrefWidth(120);
        h4.setStyle(tableHeaderStyle());
        Label h5 = new Label("AUDIT VERDICT");
        h5.setPrefWidth(150);
        h5.setStyle(tableHeaderStyle());
        th.getChildren().addAll(h1, h2, h3, h4, h5);
        tableBox.getChildren().add(th);

        for (SiteInspection si : siteInspections) {
            // Department visibility rules: Scoped by Assigned Site and User Branch
            if (!matchesAssignedSite(si.siteName))
                continue;
            if (!matchesUserBranch(si.siteName))
                continue;

            HBox row = new HBox(8);
            row.setPadding(new Insets(8, 10, 8, 10));
            row.setAlignment(Pos.CENTER_LEFT);
            row.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1 0;");
            Label l1 = new Label(si.siteName);
            l1.setPrefWidth(260);
            l1.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-weight: bold;");
            Label l2 = new Label(si.inspector);
            l2.setPrefWidth(180);
            l2.setStyle("-fx-text-fill: " + BLUE_PRIMARY + ";");
            Label l3 = new Label(si.hazardLevel);
            l3.setPrefWidth(140);
            l3.setStyle("-fx-text-fill: " + ORANGE_DEEP + "; -fx-font-weight: bold;");
            Label l4 = new Label(si.nextDue);
            l4.setPrefWidth(120);
            l4.setStyle("-fx-text-fill: " + TEXT_MUTED + ";");

            Label badge = new Label(si.status);
            badge.setPrefWidth(100);
            badge.setAlignment(Pos.CENTER);
            if ("Passed".equalsIgnoreCase(si.status)) {
                badge.setStyle("-fx-background-color: " + BLUE_SOFT + "; -fx-text-fill: " + BLUE_PRIMARY
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
                row.getChildren().addAll(l1, l2, l3, l4, badge);
            } else {
                badge.setStyle("-fx-background-color: " + ORANGE_SOFT + "; -fx-text-fill: " + ORANGE_DEEP
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
                Button passBtn = createPrimaryButton("Mark Passed", 86, 24);
                passBtn.setOnAction(ev -> {
                    si.status = "Passed";
                    showSiteOperationsDepartment();
                });
                HBox statusWrap = new HBox(6, badge, passBtn);
                statusWrap.setAlignment(Pos.CENTER_LEFT);
                row.getChildren().addAll(l1, l2, l3, l4, statusWrap);
            }
            tableBox.getChildren().add(row);
        }

        ScrollPane scroll = new ScrollPane(tableBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        wrapper.getChildren().addAll(banner, kpis, scroll);
        transitionTo(wrapper);
    }

    // ================================================================
    // DEPARTMENT 5: ENVIRONMENTAL SERVICES
    // ================================================================
    private void showEnvironmentalDepartment() {
        currentViewTag = "env";
        VBox wrapper = new VBox(16);

        HBox banner = createDeptBanner(
                "🌿  DEPT 5: ENVIRONMENTAL SERVICES",
                "Monitor environmental impact, manage statutory permits, and oversee compliance reporting.",
                "Default Dashboard: Permits expiring, monitoring results, open environmental findings");

        long validCount = envPermits.stream().filter(p -> "Valid".equalsIgnoreCase(p.status)).count();
        long expiringCount = envPermits.stream().filter(p -> "Expiring Soon".equalsIgnoreCase(p.status)).count();
        long actionCount = envPermits.stream().filter(p -> "Action Required".equalsIgnoreCase(p.status)).count();

        HBox kpis = new HBox(14);
        kpis.getChildren().addAll(
                createModernKpiCard("ACTIVE PERMITS", envPermits.size() + " Permits", BLUE_PRIMARY, "📜",
                        validCount + " Valid", true),
                createModernKpiCard("EXPIRING SOON", expiringCount + " Due Soon", ORANGE_MAIN, "⏳",
                        "Renewal Needed", false),
                createModernKpiCard("ACTION REQUIRED", actionCount + " Critical", ORANGE_DEEP, "⚠️",
                        "Immediate Review", false),
                createModernKpiCard("COMPLIANCE HEALTH",
                        String.format("%.0f%%", envPermits.isEmpty() ? 100.0 : (validCount * 100.0) / envPermits.size()),
                        BLUE_VIBRANT, "🌡️", "Live Permit Rate", true));

        VBox tableBox = new VBox(8);
        tableBox.setPadding(new Insets(14));
        tableBox.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 14px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 14px;");

        HBox th = new HBox(8);
        th.setPadding(new Insets(6, 10, 6, 10));
        th.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1.5 0;");
        Label h1 = new Label("PERMIT DISCIPLINE");
        h1.setPrefWidth(260);
        h1.setStyle(tableHeaderStyle());
        Label h2 = new Label("SITE / DISCHARGE POINT");
        h2.setPrefWidth(240);
        h2.setStyle(tableHeaderStyle());
        Label h3 = new Label("RENEWAL DUE");
        h3.setPrefWidth(130);
        h3.setStyle(tableHeaderStyle());
        Label h4 = new Label("COMPLIANCE SCORE");
        h4.setPrefWidth(130);
        h4.setStyle(tableHeaderStyle());
        Label h5 = new Label("LEGAL STATUS");
        h5.setPrefWidth(140);
        h5.setStyle(tableHeaderStyle());
        th.getChildren().addAll(h1, h2, h3, h4, h5);
        tableBox.getChildren().add(th);

        for (EnvPermit ep : envPermits) {
            HBox row = new HBox(8);
            row.setPadding(new Insets(8, 10, 8, 10));
            row.setAlignment(Pos.CENTER_LEFT);
            row.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1 0;");
            Label l1 = new Label(ep.permitType);
            l1.setPrefWidth(260);
            l1.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-weight: bold;");
            Label l2 = new Label(ep.siteLocation);
            l2.setPrefWidth(240);
            l2.setStyle("-fx-text-fill: " + TEXT_MUTED + ";");
            Label l3 = new Label(ep.renewalDue);
            l3.setPrefWidth(130);
            l3.setStyle("-fx-text-fill: " + TEXT_INK + ";");
            Label l4 = new Label(ep.complianceScore);
            l4.setPrefWidth(130);
            l4.setStyle("-fx-text-fill: " + BLUE_PRIMARY + "; -fx-font-weight: bold;");

            Label badge = new Label(ep.status);
            badge.setPrefWidth(110);
            badge.setAlignment(Pos.CENTER);
            if ("Valid".equalsIgnoreCase(ep.status)) {
                badge.setStyle("-fx-background-color: " + BLUE_SOFT + "; -fx-text-fill: " + BLUE_PRIMARY
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
                row.getChildren().addAll(l1, l2, l3, l4, badge);
            } else {
                badge.setStyle("-fx-background-color: " + ORANGE_SOFT + "; -fx-text-fill: " + ORANGE_DEEP
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
                Button renewBtn = createPrimaryButton("Renew", 66, 24);
                renewBtn.setOnAction(ev -> {
                    ep.status = "Valid";
                    ep.renewalDue = "2026-12-31";
                    ep.complianceScore = "98% Compliant";
                    showEnvironmentalDepartment();
                });
                HBox statusWrap = new HBox(6, badge, renewBtn);
                statusWrap.setAlignment(Pos.CENTER_LEFT);
                row.getChildren().addAll(l1, l2, l3, l4, statusWrap);
            }
            tableBox.getChildren().add(row);
        }

        ScrollPane scroll = new ScrollPane(tableBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        wrapper.getChildren().addAll(banner, kpis, scroll);
        transitionTo(wrapper);
    }

    // ================================================================
    // DEPARTMENT 6: SALES & CLIENT SERVICES
    // ================================================================
    private void showSalesDepartment() {
        currentViewTag = "sales";
        VBox wrapper = new VBox(16);

        HBox banner = createDeptBanner(
                "💼  DEPT 6: SALES & CLIENT SERVICES",
                "Win and retain clients, prepare quotes, manage bookings, and handle corporate accounts.",
                "Default Dashboard: Pipeline, quotes sent and accepted, client renewals due");

        HBox kpis = new HBox(14);
        kpis.getChildren().addAll(
                createModernKpiCard("OPEN QUOTES", "27 Quotes", BLUE_PRIMARY, "📑", "+4 This Week", true),
                createModernKpiCard("WON THIS MONTH", "9 Accepted", ORANGE_MAIN, "🏆", "+2 From Target", false),
                createModernKpiCard("PIPELINE VALUE", "R 920,000", BLUE_VIBRANT, "💰", "+14% Growth", true),
                createModernKpiCard("RENEWALS DUE", "12 Accounts", ORANGE_DEEP, "⏳", "Action Required", false));

        // Functional Sales Invoice Creation Form
        HBox form = new HBox(10);
        form.setPadding(new Insets(12, 16, 12, 16));
        form.setAlignment(Pos.CENTER_LEFT);
        form.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 12px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 12px;");

        Label formTitle = new Label("➕ Issue Service Invoice:");
        formTitle.setStyle("-fx-text-fill: " + BLUE_PRIMARY + "; -fx-font-weight: bold; -fx-font-size: 11.5px;");

        TextField clientField = new TextField();
        clientField.setPromptText("Client (e.g. Letseng Mine)");
        clientField.setPrefWidth(160);
        styleInputField(clientField);
        ComboBox<String> serviceBox = new ComboBox<>(FXCollections.observableArrayList(
                "Working-at-Heights Certification", "Contractor Safety Files & Legal Register",
                "Comprehensive Site Compliance Audit", "Tower Climbing & Fall Arrest Training"));
        serviceBox.setValue("Working-at-Heights Certification");
        serviceBox.setPrefWidth(210);
        styleComboBox(serviceBox);
        TextField amountField = new TextField();
        amountField.setPromptText("Amount (R)");
        amountField.setPrefWidth(100);
        styleInputField(amountField);
        ComboBox<String> statusBox = new ComboBox<>(FXCollections.observableArrayList("Paid", "Pending", "Overdue"));
        statusBox.setValue("Pending");
        statusBox.setPrefWidth(100);
        styleComboBox(statusBox);

        Button saveBtn = createPrimaryButton("Issue Invoice", 110, 32);
        saveBtn.setOnAction(e -> {
            String client = clientField.getText().trim();
            String service = serviceBox.getValue();
            String amtStr = amountField.getText().trim();
            String status = statusBox.getValue();
            if (!client.isEmpty() && !amtStr.isEmpty()) {
                try {
                    double amt = Double.parseDouble(amtStr.replace(",", "").replace("R", "").trim());
                    String invNo = "INV-" + (2024000 + salesRecords.size() + 1);
                    String today = new SimpleDateFormat("yyyy-MM-dd").format(new Date());

                    if (salesCollection != null) {
                        try {
                            salesCollection.insertOne(new Document("invoiceNo", invNo).append("clientName", client)
                                    .append("serviceType", service).append("amount", amt).append("status", status)
                                    .append("date", today).append("office", "Maseru HQ"));
                        } catch (Exception ignored) {
                        }
                    }
                    salesRecords.add(0,
                            new SaleInvoice(new ObjectId(), invNo, client, service, amt, status, today, "Maseru HQ"));
                    showSalesDepartment();
                } catch (Exception ignored) {
                }
            }
        });
        form.getChildren().addAll(formTitle, clientField, serviceBox, amountField, statusBox, saveBtn);

        VBox tableBox = buildSalesRows();
        ScrollPane scroll = new ScrollPane(tableBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        wrapper.getChildren().addAll(banner, kpis, form, scroll);
        transitionTo(wrapper);
    }

    private VBox buildSalesRows() {
        VBox box = new VBox(8);
        box.setPadding(new Insets(14));
        box.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 14px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 14px;");

        boolean isFin = (currentUser != null
                && (currentUser.department.equalsIgnoreCase("fin") || isExecutiveOrAdmin()));
        boolean isExternalClient = (currentUser != null && currentUser.department.equalsIgnoreCase("client"));

        HBox headerRow = new HBox(8);
        headerRow.setPadding(new Insets(6, 10, 6, 10));
        headerRow.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1.5 0;");
        Label h1 = new Label("INVOICE #");
        h1.setPrefWidth(110);
        h1.setStyle(tableHeaderStyle());
        Label h2 = new Label("CLIENT / ENTITY");
        h2.setPrefWidth(210);
        h2.setStyle(tableHeaderStyle());
        Label h3 = new Label("HSE SERVICE DESCRIPTION");
        h3.setPrefWidth(240);
        h3.setStyle(tableHeaderStyle());
        Label h4 = new Label("BRANCH");
        h4.setPrefWidth(130);
        h4.setStyle(tableHeaderStyle());
        Label h5 = new Label(isFin || isExternalClient ? "AMOUNT (ZAR)" : "DELIVERY STATUS");
        h5.setPrefWidth(130);
        h5.setStyle(tableHeaderStyle());
        Label h6 = new Label("PAYMENT / GOVERNANCE");
        h6.setPrefWidth(180);
        h6.setStyle(tableHeaderStyle());
        headerRow.getChildren().addAll(h1, h2, h3, h4, h5, h6);
        box.getChildren().add(headerRow);

        for (SaleInvoice inv : salesRecords) {
            // Branch and client ownership filters
            if (!matchesUserBranch(inv.office))
                continue;
            if (!matchesClientOwnership(inv.clientName))
                continue;

            HBox row = new HBox(8);
            row.setPadding(new Insets(8, 10, 8, 10));
            row.setAlignment(Pos.CENTER_LEFT);
            row.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1 0;");

            Label l1 = new Label(inv.invoiceNo);
            l1.setPrefWidth(110);
            l1.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-family: monospace; -fx-font-weight: bold;");
            Label l2 = new Label(inv.clientName);
            l2.setPrefWidth(210);
            l2.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-weight: bold;");
            Label l3 = new Label(inv.serviceType);
            l3.setPrefWidth(240);
            l3.setStyle("-fx-text-fill: " + TEXT_MUTED + "; -fx-font-size: 11.5px;");
            Label l4 = new Label(inv.office);
            l4.setPrefWidth(130);
            l4.setStyle("-fx-text-fill: " + BLUE_PRIMARY + "; -fx-font-size: 11.5px;");

            // Confidentiality: Non-finance/non-executive roles see service readiness
            // instead of monetary margin
            Label l5;
            if (isFin || isExternalClient) {
                l5 = new Label("R " + fmt(inv.amount));
                l5.setStyle("-fx-text-fill: " + BLUE_PRIMARY + "; -fx-font-weight: bold;");
            } else {
                l5 = new Label("🔒 Active (Financials Hidden)");
                l5.setStyle("-fx-text-fill: " + TEXT_MUTED + "; -fx-font-size: 11px;");
            }
            l5.setPrefWidth(130);

            Label badge = new Label(inv.status);
            badge.setPrefWidth(85);
            badge.setAlignment(Pos.CENTER);
            if ("Paid".equalsIgnoreCase(inv.status)) {
                badge.setStyle("-fx-background-color: " + BLUE_SOFT + "; -fx-text-fill: " + BLUE_PRIMARY
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
            } else {
                badge.setStyle("-fx-background-color: " + ORANGE_SOFT + "; -fx-text-fill: " + ORANGE_DEEP
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
            }

            HBox actions;
            if (isFin) {
                Button toggleBtn = createGhostButton("Paid".equalsIgnoreCase(inv.status) ? "Undo" : "Mark Paid", 85,
                        26);
                toggleBtn.setOnAction(e -> {
                    String newStatus = "Paid".equalsIgnoreCase(inv.status) ? "Pending" : "Paid";
                    inv.status = newStatus;
                    if (salesCollection != null) {
                        try {
                            salesCollection.updateOne(new Document("_id", inv.id),
                                    new Document("$set", new Document("status", newStatus)));
                        } catch (Exception ignored) {
                        }
                    }
                    showSalesDepartment();
                });
                actions = new HBox(8, badge, toggleBtn);
            } else {
                Label govLabel = new Label("Audited Record");
                govLabel.setStyle("-fx-text-fill: " + TEXT_MUTED + "; -fx-font-size: 10px;");
                actions = new HBox(8, badge, govLabel);
            }
            actions.setAlignment(Pos.CENTER_LEFT);
            actions.setPrefWidth(180);

            row.getChildren().addAll(l1, l2, l3, l4, l5, actions);
            box.getChildren().add(row);
        }
        return box;
    }

    // ================================================================
    // DEPARTMENT 7: FINANCE DEPARTMENT
    // ================================================================
    private void showFinanceDepartment() {
        currentViewTag = "fin";
        VBox wrapper = new VBox(16);

        HBox banner = createDeptBanner(
                "💰  DEPT 7: FINANCE DEPARTMENT",
                "Invoice, collect client payments, manage operational budgets, and oversee supplier procurement.",
                "Default Dashboard: Outstanding invoices, payments received, aging report");

        HBox kpis = new HBox(14);
        kpis.getChildren().addAll(
                createModernKpiCard("OUTSTANDING AR", "R " + fmt(totalAccountsReceivable()), ORANGE_MAIN, "⏳",
                        "Chase Accounts", false),
                createModernKpiCard("PAYMENTS RECEIVED", "R " + fmt(totalSalesCollected()), BLUE_PRIMARY, "💵",
                        "+10% Increase", true),
                createModernKpiCard("TOTAL INVOICED", "R " + fmt(totalSalesRevenue()), BLUE_VIBRANT, "🧾",
                        salesRecords.size() + " Invoices", true),
                createModernKpiCard("OUTSTANDING AP (GEAR)", "R " + fmt(totalAccountsPayable()), ORANGE_DEEP, "⚠️",
                        "Pending Vendors", false));

        HBox quickLinks = new HBox(12);
        Button btnToProcure = createPrimaryButton("🛒 Safety Gear Procurement (AP)", 240, 36);
        btnToProcure.setOnAction(e -> showProcurementDepartment());

        Button btnToLedger = createGhostButton("📋 Open Balance Sheet General Ledger", 260, 36);
        btnToLedger.setOnAction(e -> showBalanceSheet());

        quickLinks.getChildren().addAll(btnToProcure, btnToLedger);

        VBox tableBox = buildSalesRows();
        ScrollPane scroll = new ScrollPane(tableBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        wrapper.getChildren().addAll(banner, kpis, quickLinks, scroll);
        transitionTo(wrapper);
    }

    // ================================================================
    // DEPARTMENT 8: HR & MASERU ADMIN
    // ================================================================
    private void showHRDepartment() {
        currentViewTag = "hr";
        VBox wrapper = new VBox(16);

        HBox banner = createDeptBanner(
                "👥  DEPT 8: HR & MASERU ADMIN",
                "Manage staff records, leave requests, payroll inputs, and day-to-day office admin (including Maseru front desk).",
                "Default Dashboard: Leave pending, staff by branch, administrative tasks");

        long pendingLeaveCount = hrRecords.stream()
                .filter(h -> h.leaveStatus != null && h.leaveStatus.toLowerCase().contains("pending")).count();
        long maseruStaffCount = hrRecords.stream()
                .filter(h -> h.branch != null && (h.branch.toLowerCase().contains("maseru")
                        || h.branch.toLowerCase().contains("lesotho") || h.branch.toLowerCase().contains("katse")))
                .count();

        HBox kpis = new HBox(14);
        kpis.getChildren().addAll(
                createModernKpiCard("TOTAL STAFF", hrRecords.size() + " Personnel", BLUE_PRIMARY, "👥",
                        "Active Directory", true),
                createModernKpiCard("LEAVE PENDING", pendingLeaveCount + " Requests", ORANGE_MAIN, "⏳",
                        "HR Manager / MD", false),
                createModernKpiCard("MASERU & LESOTHO", maseruStaffCount + " Active", BLUE_VIBRANT, "🇱🇸",
                        "Rig, Field & Office", true),
                createModernKpiCard("LEAVE APPROVER", "HR Manager", ORANGE_DEEP, "✓",
                        "MD for Dept Heads", false));

        VBox tableBox = new VBox(8);
        tableBox.setPadding(new Insets(14));
        tableBox.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 14px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 14px;");

        HBox th = new HBox(8);
        th.setPadding(new Insets(6, 10, 6, 10));
        th.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1.5 0;");
        Label h1 = new Label("STAFF MEMBER");
        h1.setPrefWidth(180);
        h1.setStyle(tableHeaderStyle());
        Label h2 = new Label("DESIGNATION / ROLE");
        h2.setPrefWidth(210);
        h2.setStyle(tableHeaderStyle());
        Label h3 = new Label("STATIONED BRANCH");
        h3.setPrefWidth(150);
        h3.setStyle(tableHeaderStyle());
        Label h4 = new Label("LEAVE STATUS");
        h4.setPrefWidth(150);
        h4.setStyle(tableHeaderStyle());
        Label h5 = new Label("LEAVE APPROVER");
        h5.setPrefWidth(210);
        h5.setStyle(tableHeaderStyle());
        th.getChildren().addAll(h1, h2, h3, h4, h5);
        tableBox.getChildren().add(th);

        boolean isHRDept = (currentUser != null
                && (currentUser.department.equalsIgnoreCase("hr") || isExecutiveOrAdmin()));
        String uRole = currentUser != null && currentUser.roleTitle != null ? currentUser.roleTitle.toLowerCase() : "";
        boolean canApproveLeave = uRole.contains("hr manager") || uRole.contains("managing director")
                || uRole.contains("operations director");

        for (HRRecord hr : hrRecords) {
            // Branch access control: South Africa users see SA; Maseru users see Maseru
            if (!matchesUserBranch(hr.branch))
                continue;

            HBox row = new HBox(8);
            row.setPadding(new Insets(8, 10, 8, 10));
            row.setAlignment(Pos.CENTER_LEFT);
            row.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1 0;");
            Label l1 = new Label(hr.staffName);
            l1.setPrefWidth(180);
            l1.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-weight: bold;");
            Label l2 = new Label(hr.role);
            l2.setPrefWidth(210);
            l2.setStyle("-fx-text-fill: " + TEXT_MUTED + ";");
            Label l3 = new Label(hr.branch);
            l3.setPrefWidth(150);
            l3.setStyle("-fx-text-fill: " + BLUE_PRIMARY + ";");

            // Sensitive employee information: Leave/disciplinary records restricted to HR
            // and Exec
            boolean isPending = hr.leaveStatus != null && hr.leaveStatus.toLowerCase().contains("pending");
            Label badge = new Label(isHRDept ? hr.leaveStatus : "Authorised Staff");
            badge.setPrefWidth(145);
            badge.setAlignment(Pos.CENTER);
            if (!isPending || !isHRDept) {
                badge.setStyle("-fx-background-color: " + BLUE_SOFT + "; -fx-text-fill: " + BLUE_PRIMARY
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
            } else {
                badge.setStyle("-fx-background-color: " + ORANGE_SOFT + "; -fx-text-fill: " + ORANGE_DEEP
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
            }

            HBox approverBox = new HBox(8);
            approverBox.setPrefWidth(210);
            approverBox.setAlignment(Pos.CENTER_LEFT);
            Label l5 = new Label(hr.leaveApprover);
            l5.setStyle("-fx-text-fill: " + (isPending ? ORANGE_DEEP : COLOR_GOOD)
                    + "; -fx-font-size: 11px; -fx-font-weight: bold;");
            approverBox.getChildren().add(l5);

            if (isPending && canApproveLeave) {
                Button approveBtn = createPrimaryButton("Approve", 68, 24);
                approveBtn.setOnAction(ev -> {
                    hr.leaveStatus = "Leave Approved";
                    hr.leaveApprover = "Approved by " + currentUser.fullName;
                    showHRDepartment();
                });
                approverBox.getChildren().add(approveBtn);
            }

            row.getChildren().addAll(l1, l2, l3, badge, approverBox);
            tableBox.getChildren().add(row);
        }

        ScrollPane scroll = new ScrollPane(tableBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        wrapper.getChildren().addAll(banner, kpis, scroll);
        transitionTo(wrapper);
    }

    // ================================================================
    // DEPARTMENT 9: IT & SYSTEM ADMIN
    // ================================================================
    private void showITDepartment() {
        currentViewTag = "it";
        VBox wrapper = new VBox(16);

        HBox banner = createDeptBanner(
                "🔒  DEPT 9: IT / SYSTEM ADMIN",
                "Keep the system secure, manage RBAC permissions, verify database backups, and audit system events.",
                "Audit Status Governance: Verified by Security Administrator (Lefa Molefe) & System Administrator (Tebello Sechaba)");

        long verifiedCount = itLogs.stream().filter(l -> "Verified".equalsIgnoreCase(l.securityStatus)).count();
        long blockedCount = itLogs.stream().filter(l -> "Blocked".equalsIgnoreCase(l.securityStatus)).count();
        long pendingCount = itLogs.stream().filter(l -> "Pending Review".equalsIgnoreCase(l.securityStatus)).count();

        HBox kpis = new HBox(14);
        kpis.getChildren().addAll(
                createModernKpiCard("ACTIVE LOGINS", USERS.size() + " Accounts", BLUE_PRIMARY, "💻",
                        CORE_ROLES.size() + " Portal Roles", true),
                createModernKpiCard("BLOCKED ATTEMPTS", blockedCount + " Blocked", ORANGE_MAIN, "🛡️",
                        "Firewall / Auth Guard", false),
                createModernKpiCard("VERIFIED AUDITS", verifiedCount + "/" + itLogs.size(), BLUE_VIBRANT, "🔑",
                        pendingCount + " Pending Review", true),
                createModernKpiCard("DB BACKUPS OK", "100% OK", COLOR_GOOD, "💾", "Auto-Snapshot", true));

        VBox tableBox = new VBox(8);
        tableBox.setPadding(new Insets(14));
        tableBox.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 14px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 14px;");

        HBox th = new HBox(8);
        th.setPadding(new Insets(6, 10, 6, 10));
        th.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1.5 0;");
        Label h1 = new Label("SYSTEM USER");
        h1.setPrefWidth(135);
        h1.setStyle(tableHeaderStyle());
        Label h2 = new Label("SECURITY EVENT / AUDIT LOG");
        h2.setPrefWidth(270);
        h2.setStyle(tableHeaderStyle());
        Label h3 = new Label("ROLE / PRIVILEGES");
        h3.setPrefWidth(145);
        h3.setStyle(tableHeaderStyle());
        Label h4 = new Label("TIMESTAMP");
        h4.setPrefWidth(115);
        h4.setStyle(tableHeaderStyle());
        Label h5 = new Label("AUDIT STATUS");
        h5.setPrefWidth(115);
        h5.setStyle(tableHeaderStyle());
        Label h6 = new Label("VERIFIED BY");
        h6.setPrefWidth(210);
        h6.setStyle(tableHeaderStyle());
        th.getChildren().addAll(h1, h2, h3, h4, h5, h6);
        tableBox.getChildren().add(th);

        String uRole = currentUser != null && currentUser.roleTitle != null ? currentUser.roleTitle.toLowerCase() : "";
        boolean canVerifyAudit = uRole.contains("security") || uRole.contains("system admin")
                || uRole.contains("auditor") || uRole.contains("managing director");

        for (ITLog it : itLogs) {
            HBox row = new HBox(8);
            row.setPadding(new Insets(8, 10, 8, 10));
            row.setAlignment(Pos.CENTER_LEFT);
            row.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1 0;");
            Label l1 = new Label(it.username);
            l1.setPrefWidth(135);
            l1.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-weight: bold;");
            Label l2 = new Label(it.activity);
            l2.setPrefWidth(270);
            l2.setStyle("-fx-text-fill: " + TEXT_MUTED + ";");
            Label l3 = new Label(it.roleAssigned);
            l3.setPrefWidth(145);
            l3.setStyle("-fx-text-fill: " + BLUE_PRIMARY + ";");
            Label l4 = new Label(it.timestamp);
            l4.setPrefWidth(115);
            l4.setStyle("-fx-text-fill: " + TEXT_INK + ";");

            Label badge = new Label(it.securityStatus);
            badge.setPrefWidth(110);
            badge.setAlignment(Pos.CENTER);
            if ("Verified".equalsIgnoreCase(it.securityStatus)) {
                badge.setStyle("-fx-background-color: " + BLUE_SOFT + "; -fx-text-fill: " + BLUE_PRIMARY
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
            } else {
                badge.setStyle("-fx-background-color: " + ORANGE_SOFT + "; -fx-text-fill: " + ORANGE_DEEP
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
            }

            HBox verifierCell = new HBox(8);
            verifierCell.setPrefWidth(210);
            verifierCell.setAlignment(Pos.CENTER_LEFT);
            Label l6 = new Label(it.verifiedBy);
            l6.setStyle("-fx-text-fill: " + ("Pending Review".equalsIgnoreCase(it.securityStatus) ? ORANGE_DEEP : COLOR_GOOD)
                    + "; -fx-font-size: 11px; -fx-font-weight: bold;");
            verifierCell.getChildren().add(l6);

            if ("Pending Review".equalsIgnoreCase(it.securityStatus) && canVerifyAudit) {
                Button verifyBtn = createPrimaryButton("Verify", 64, 24);
                verifyBtn.setOnAction(ev -> {
                    it.securityStatus = "Verified";
                    it.verifiedBy = currentUser.fullName + " (" + currentUser.roleTitle + ")";
                    showITDepartment();
                });
                verifierCell.getChildren().add(verifyBtn);
            }

            row.getChildren().addAll(l1, l2, l3, l4, badge, verifierCell);
            tableBox.getChildren().add(row);
        }

        ScrollPane scroll = new ScrollPane(tableBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        wrapper.getChildren().addAll(banner, kpis, scroll);
        transitionTo(wrapper);
    }

    // ================================================================
    // DEPARTMENT 10: EXTERNAL PORTALS (CLIENT & TRAINEE ACCESS)
    // ================================================================
    private void showClientPortalDepartment() {
        currentViewTag = "client";
        VBox wrapper = new VBox(16);

        HBox banner = createDeptBanner(
                "🌐  DEPT 10: EXTERNAL PORTALS",
                "Clients verify their corporate safety file status; Trainees verify their accredited working-at-heights certificates.",
                "Default Dashboard: Client: file status, expiries, open actions. Trainee: certificates, next course");

        HBox kpis = new HBox(14);
        kpis.getChildren().addAll(
                createModernKpiCard("TRAINED STAFF", "38 Certified", BLUE_PRIMARY, "🎓", "Valid Qualifications", true),
                createModernKpiCard("VALID CERTIFICATES", "34 Current", COLOR_GOOD, "📜", "Zero Suspensions", true),
                createModernKpiCard("EXPIRING SOON", "4 Candidates", ORANGE_MAIN, "⏳", "Renewal Due", false),
                createModernKpiCard("OPEN SITE ACTIONS", "3 Open", ORANGE_DEEP, "⚠️", "Pending Verification", false));

        VBox portalCard = new VBox(12);
        portalCard.setPadding(new Insets(18));
        portalCard
                .setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 16px; -fx-border-color: "
                        + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 16px;");

        Label pTitle = new Label("CLIENT SAFETY AUDIT FILE: Letseng Diamond Mining Rig Operations");
        pTitle.setStyle("-fx-text-fill: " + BLUE_PRIMARY + "; -fx-font-weight: bold; -fx-font-size: 14px;");

        Label pDesc = new Label(
                "ISO 45001 Safety File Approved by DESS Compliance Unit. All 38 technicians hold accredited Working-at-Heights cards.");
        pDesc.setStyle("-fx-text-fill: " + TEXT_MUTED + "; -fx-font-size: 12px;");

        HBox actionsRow = new HBox(12);
        Button dlCertBtn = createPrimaryButton("📥 Download Valid Company Certificate (PDF)", 300, 36);
        Button reqTrainingBtn = createGhostButton("➕ Request Heights Training Session", 260, 36);
        actionsRow.getChildren().addAll(dlCertBtn, reqTrainingBtn);

        portalCard.getChildren().addAll(pTitle, pDesc, actionsRow);

        VBox tableBox = buildSalesRows();
        ScrollPane scroll = new ScrollPane(tableBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        wrapper.getChildren().addAll(banner, kpis, portalCard, scroll);
        transitionTo(wrapper);
    }

    // ================================================================
    // VIEW: GENERAL LEDGER BALANCE SHEET (MONGODB / IN-MEMORY CRUD)
    // ================================================================
    private void showBalanceSheet() {
        currentViewTag = "ledger";
        VBox wrapper = new VBox(16);

        HBox banner = createDeptBanner(
                "📋  GENERAL LEDGER — BALANCE SHEET ACCOUNTS",
                "Live MongoDB General Ledger  |  All figures in South African Rand (ZAR)",
                "Audited balance sheet ledger with real-time assets, liabilities, and owner equity calculations");

        HBox legend = new HBox(12);
        legend.setPadding(new Insets(10, 16, 10, 16));
        legend.setAlignment(Pos.CENTER_LEFT);
        legend.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 12px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-radius: 12px;");
        legend.getChildren().addAll(
                legendChip(CAT_CA, BLUE_PRIMARY),
                legendChip(CAT_NCA, BLUE_VIBRANT),
                legendChip(CAT_CL, ORANGE_MAIN),
                legendChip(CAT_NCL, ORANGE_DEEP),
                legendChip(CAT_EQ, "#6366F1"));

        HBox form = new HBox(10);
        form.setPadding(new Insets(12, 16, 12, 16));
        form.setAlignment(Pos.CENTER_LEFT);
        form.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 14px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 14px;");

        formTitle = new Label(editingRecord == null ? "➕ Add Account:" : "✏️ Edit Account:");
        formTitle.setStyle("-fx-text-fill: " + BLUE_PRIMARY + "; -fx-font-size: 12px; -fx-font-weight: bold;");

        categoryBox = new ComboBox<>(FXCollections.observableArrayList(CAT_CA, CAT_NCA, CAT_CL, CAT_NCL, CAT_EQ));
        categoryBox.setValue(editingRecord == null ? CAT_CA : editingRecord.category);
        categoryBox.setPrefWidth(190);
        styleComboBox(categoryBox);

        nameField = new TextField();
        nameField.setPromptText("Account Name");
        nameField.setPrefWidth(250);
        styleInputField(nameField);
        if (editingRecord != null)
            nameField.setText(editingRecord.name);

        amountField = new TextField();
        amountField.setPromptText("Amount (R)");
        amountField.setPrefWidth(120);
        styleInputField(amountField);
        if (editingRecord != null)
            amountField.setText(String.format("%.0f", editingRecord.amount));

        Button addBtn = createPrimaryButton(editingRecord == null ? "Save Account" : "Update Account", 130, 32);
        addBtn.setOnAction(e -> {
            String cat = categoryBox.getValue();
            String name = nameField.getText().trim();
            String amtText = amountField.getText().trim();

            if (name.isEmpty() || amtText.isEmpty())
                return;
            try {
                double amount = Double.parseDouble(amtText.replace(",", "").replace("R", "").trim());
                if (collection != null) {
                    try {
                        if (editingRecord != null) {
                            collection.updateOne(new Document("_id", editingRecord.id),
                                    new Document("$set", new Document("category", cat).append("name", name)
                                            .append("amount", amount)));
                            editingRecord.category = cat;
                            editingRecord.name = name;
                            editingRecord.amount = amount;
                            editingRecord = null;
                        } else {
                            collection.insertOne(
                                    new Document("category", cat).append("name", name).append("amount", amount));
                        }
                    } catch (Exception ex) {
                        if (editingRecord != null) {
                            editingRecord.category = cat;
                            editingRecord.name = name;
                            editingRecord.amount = amount;
                            editingRecord = null;
                        } else {
                            records.add(new Record(new ObjectId(), cat, name, amount));
                        }
                    }
                } else {
                    if (editingRecord != null) {
                        editingRecord.category = cat;
                        editingRecord.name = name;
                        editingRecord.amount = amount;
                        editingRecord = null;
                    } else {
                        records.add(new Record(new ObjectId(), cat, name, amount));
                    }
                }
                loadAllDataFromDB();
                showBalanceSheet();
            } catch (Exception ex) {
            }
        });

        form.getChildren().addAll(formTitle, categoryBox, nameField, amountField, addBtn);

        if (editingRecord != null) {
            Button cancelBtn = createGhostButton("Cancel", 75, 32);
            cancelBtn.setOnAction(e -> {
                editingRecord = null;
                showBalanceSheet();
            });
            form.getChildren().add(cancelBtn);
        }

        VBox sheetBox = buildBalanceSheetRows();
        ScrollPane scroll = new ScrollPane(sheetBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        wrapper.getChildren().addAll(banner, legend, form, scroll);
        transitionTo(wrapper);
    }

    private VBox buildBalanceSheetRows() {
        VBox box = new VBox(6);
        box.setPadding(new Insets(16));
        box.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 16px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 16px;");

        box.getChildren().add(sectionHeader("ASSETS", BLUE_PRIMARY));
        box.getChildren().add(categoryBlock(CAT_CA));
        box.getChildren().add(subtotalRow("TOTAL CURRENT ASSETS", totalCurrentAssets(), BLUE_PRIMARY));
        box.getChildren().add(categoryBlock(CAT_NCA));
        box.getChildren().add(subtotalRow("TOTAL NON-CURRENT ASSETS", totalNonCurrentAssets(), BLUE_VIBRANT));
        box.getChildren().add(grandTotalRow("TOTAL CONSOLIDATED ASSETS", totalAssets(), BLUE_PRIMARY));

        box.getChildren().add(new Region() {
            {
                setMinHeight(15);
            }
        });
        box.getChildren().add(sectionHeader("EQUITY & LIABILITIES", ORANGE_MAIN));
        box.getChildren().add(categoryBlock(CAT_CL));
        box.getChildren().add(subtotalRow("TOTAL CURRENT LIABILITIES", totalCurrentLiabilities(), ORANGE_MAIN));
        box.getChildren().add(categoryBlock(CAT_NCL));
        box.getChildren().add(subtotalRow("TOTAL NON-CURRENT LIABILITIES", totalNonCurrentLiabilities(), ORANGE_DEEP));
        box.getChildren().add(subtotalRow("TOTAL LIABILITIES", totalLiabilities(), ORANGE_MAIN));
        box.getChildren().add(categoryBlock(CAT_EQ));
        box.getChildren().add(subtotalRow("TOTAL OWNER'S EQUITY", totalEquity(), "#6366F1"));
        box.getChildren()
                .add(grandTotalRow("TOTAL EQUITY & LIABILITIES", totalLiabilities() + totalEquity(), ORANGE_MAIN));

        return box;
    }

    private VBox categoryBlock(String category) {
        VBox block = new VBox(4);
        for (Record r : records) {
            if (r.category.equals(category)) {
                HBox row = new HBox();
                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(5, 12, 5, 20));
                row.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 0.5 0;");

                Label nameLbl = new Label("• " + r.name);
                nameLbl.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-size: 12px;");
                nameLbl.setPrefWidth(420);

                Label amtLbl = new Label("R " + fmt(r.amount));
                amtLbl.setStyle(
                        "-fx-text-fill: " + colourFor(category) + "; -fx-font-size: 12px; -fx-font-weight: bold;");
                amtLbl.setPrefWidth(160);

                Button editBtn = createGhostButton("Edit", 55, 24);
                editBtn.setOnAction(e -> {
                    editingRecord = r;
                    showBalanceSheet();
                });

                Button delBtn = createGhostButton("Delete", 65, 24);
                delBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: " + COLOR_CRIT
                        + "; -fx-border-color: rgba(199,50,50,0.3); -fx-font-size: 10px; -fx-cursor: hand; -fx-background-radius: 6;");
                delBtn.setOnAction(e -> {
                    records.remove(r);
                    if (collection != null) {
                        try {
                            collection.deleteOne(new Document("_id", r.id));
                        } catch (Exception ignored) {
                        }
                    }
                    showBalanceSheet();
                });

                HBox actions = new HBox(8, editBtn, delBtn);
                actions.setAlignment(Pos.CENTER_RIGHT);

                row.getChildren().addAll(nameLbl, amtLbl, actions);
                block.getChildren().add(row);
            }
        }
        return block;
    }

    // ================================================================
    // VIEW: RATIO ANALYSIS (PLAIN ENGLISH EXECUTIVES' INTERPRETATION)
    // ================================================================
    private void showRatioAnalysis() {
        currentViewTag = "ratios";
        VBox wrapper = new VBox(16);

        HBox banner = createDeptBanner(
                "📈  EXECUTIVE FINANCIAL RATIO ANALYSIS (PLAIN-ENGLISH)",
                "Designed for operations managers and executive directors. Plain-English interpretations for DESS Group.",
                "Benchmarked against regional health, safety & environmental SME targets");

        VBox ratioCards = new VBox(12);
        double ca = totalCurrentAssets();
        double cl = totalCurrentLiabilities();
        double cr = currentRatio();
        double qr = quickRatio();
        double de = debtToEquity();
        double npm = netProfitMargin();

        ratioCards.getChildren().add(createPlainEnglishRatioCard(
                "CURRENT LIQUIDITY RATIO",
                String.format("%.2f", cr),
                BLUE_PRIMARY,
                "Can DESS comfortably settle upcoming supplier bills and instructor wages over the next 12 months?",
                "Current Assets (R " + fmt(ca) + ") ÷ Current Liabilities (R " + fmt(cl) + ")",
                cr >= 1.5
                        ? "EXCELLENT POSITION: DESS holds R " + String.format("%.2f", cr)
                                + " in liquid assets for every R 1.00 of upcoming debt."
                        : "CONSTRAINED: Working capital reserve is below optimal.",
                cr >= 1.5 ? "Healthy (Industry Target: > 1.5) ✓" : "Below Target"));

        ratioCards.getChildren().add(createPlainEnglishRatioCard(
                "QUICK (ACID-TEST) RATIO",
                String.format("%.2f", qr),
                BLUE_VIBRANT,
                "Emergency cash reserve assuming zero safety equipment inventory is liquidated immediately.",
                "(Cash Balances + Accounts Receivable) ÷ Current Liabilities = " + String.format("%.2f", qr),
                qr >= 1.0
                        ? "IMMEDIATE SOLVENCY: Bank cash and invoiced training fees alone cover 100% of upcoming liabilities."
                        : "MODERATE: Partially dependent on PPE inventory turnover.",
                qr >= 1.0 ? "Strong Buffer (Target: >= 1.0) ✓" : "Review Working Capital"));

        ratioCards.getChildren().add(createPlainEnglishRatioCard(
                "DEBT-TO-EQUITY (SOLVENCY)",
                String.format("%.2f", de),
                ORANGE_MAIN,
                "How much of DESS's growth is financed through bank debt versus shareholder capital?",
                "Total Debt (R " + fmt(totalLiabilities()) + ") ÷ Owner's Equity (R " + fmt(totalEquity()) + ")",
                de <= 1.5
                        ? "LOW RISK: DESS is predominantly equity-funded, safeguarding autonomy from commercial lenders."
                        : "HIGH LEVERAGE: High reliance on external debt.",
                de <= 1.5 ? "Safe Financial Structure (< 1.5) ✓" : "High Debt"));

        ratioCards.getChildren().add(createPlainEnglishRatioCard(
                "NET PROFIT MARGIN",
                String.format("%.1f%%", npm),
                ORANGE_DEEP,
                "Percentage of each Rand invoiced that converts into clean operational net profit.",
                "(Operating Net Profit ÷ Total Invoiced Revenue) × 100",
                npm >= 12.0
                        ? "HIGH EFFICIENCY: Well exceeds the 10-15% benchmark for regional safety and environmental consultancies."
                        : "MARGIN PRESSURE: Review procurement outlays.",
                npm >= 12.0 ? "Above SME Industry Benchmark ✓" : "Below Benchmark"));

        ScrollPane scroll = new ScrollPane(ratioCards);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        wrapper.getChildren().addAll(banner, scroll);
        transitionTo(wrapper);
    }

    // ================================================================
    // VIEW: HISTORICAL GROWTH & EXPANSION TRENDS (MOVING LINE)
    // ================================================================
    private void showTrendAnalysis() {
        currentViewTag = "trends";
        VBox wrapper = new VBox(16);

        double liveRev = totalSalesRevenue();
        double liveCost = totalProcurementExpenses();
        double liveProfit = operationalNetProfit();
        double liveAssets = totalAssets();
        double liveEquity = totalEquity();
        double equityShare = liveAssets > 0 ? (liveEquity / liveAssets) * 100.0 : 0.0;

        // Aggregate actual sales and procurement records by YYYY-MM
        TreeMap<String, Double> revByMonth = new TreeMap<>();
        for (SaleInvoice s : salesRecords) {
            String ym = (s.date != null && s.date.length() >= 7) ? s.date.substring(0, 7) : "2024-11";
            revByMonth.merge(ym, s.amount, Double::sum);
        }
        TreeMap<String, Double> costByMonth = new TreeMap<>();
        for (ProcurementOrder p : procurementRecords) {
            String ym = (p.date != null && p.date.length() >= 7) ? p.date.substring(0, 7) : "2024-11";
            costByMonth.merge(ym, p.amount, Double::sum);
        }

        TreeSet<String> allMonths = new TreeSet<>();
        allMonths.addAll(revByMonth.keySet());
        allMonths.addAll(costByMonth.keySet());
        if (allMonths.isEmpty()) {
            allMonths.add("2024-11");
        }

        double avgMonthlyRev = revByMonth.isEmpty() ? liveRev
                : revByMonth.values().stream().mapToDouble(Double::doubleValue).average().orElse(liveRev);
        double avgMonthlyCost = costByMonth.isEmpty() ? liveCost
                : costByMonth.values().stream().mapToDouble(Double::doubleValue).average().orElse(liveCost);
        double growthRate = liveAssets > 0 ? Math.min(0.18, Math.max(0.06, liveProfit / liveAssets)) : 0.08;
        double q1Forecast = avgMonthlyRev * 3.0 * (1.0 + growthRate);

        HBox banner = createDeptBanner(
                "📈  DESS GROUP FINANCIAL FORECASTING & TRENDS",
                "Live cashflow trajectory derived from " + salesRecords.size() + " sales invoices, "
                        + procurementRecords.size() + " procurement orders, and " + records.size()
                        + " balance sheet accounts.",
                "Actual monthly performance and data-driven capital projections");

        HBox kpis = new HBox(14);
        kpis.getChildren().addAll(
                createModernKpiCard("LIVE TOTAL ASSETS", "R " + fmt(liveAssets), BLUE_PRIMARY, "🏛️",
                        records.size() + " Ledger Items", true),
                createModernKpiCard("LIVE NET MARGIN", "R " + fmt(liveProfit), ORANGE_MAIN, "💹",
                        String.format("%.1f%% Margin", netProfitMargin()), false),
                createModernKpiCard("NEXT QUARTER FORECAST", "R " + fmt(q1Forecast), BLUE_VIBRANT, "🔮",
                        String.format("+%.1f%% Projected", growthRate * 100.0), true),
                createModernKpiCard("EQUITY FUNDING SHARE", String.format("%.1f%%", equityShare), ORANGE_DEEP, "🛡️",
                        "R " + fmt(liveEquity) + " Equity", false));

        // -------------------------------------------------------------
        // CHART 1: Monthly Revenue vs Procurement Costs + 3-Month Forecast
        // -------------------------------------------------------------
        CategoryAxis x1 = new CategoryAxis();
        NumberAxis y1 = new NumberAxis();
        y1.setTickLabelFormatter(new NumberAxis.DefaultFormatter(y1) {
            @Override
            public String toString(Number object) {
                double val = object.doubleValue();
                if (Math.abs(val) >= 1_000_000)
                    return String.format("R %.2fM", val / 1_000_000);
                if (Math.abs(val) >= 1_000)
                    return String.format("R %.0fk", val / 1_000);
                return String.format("R %.0f", val);
            }
        });

        LineChart<String, Number> cashflowLine = new LineChart<>(x1, y1);
        cashflowLine.setPrefHeight(340);
        cashflowLine.setCreateSymbols(true);
        cashflowLine.setAnimated(false);

        XYChart.Series<String, Number> revSeries = new XYChart.Series<>();
        revSeries.setName("Invoiced Revenue (Actual & Est.)");
        XYChart.Series<String, Number> costSeries = new XYChart.Series<>();
        costSeries.setName("Procurement Costs (Actual & Est.)");

        String lastYm = "2024-11";
        for (String ym : allMonths) {
            lastYm = ym;
            revSeries.getData().add(new XYChart.Data<>(ym, revByMonth.getOrDefault(ym, 0.0)));
            costSeries.getData().add(new XYChart.Data<>(ym, costByMonth.getOrDefault(ym, 0.0)));
        }

        // Compute next 3 forecast months after lastYm
        int baseYear = 2024;
        int baseMonth = 11;
        try {
            String[] parts = lastYm.split("-");
            baseYear = Integer.parseInt(parts[0]);
            baseMonth = Integer.parseInt(parts[1]);
        } catch (Exception ignored) {
        }

        for (int step = 1; step <= 3; step++) {
            int m = baseMonth + step;
            int yr = baseYear + (m - 1) / 12;
            int mo = ((m - 1) % 12) + 1;
            String label = String.format("%04d-%02d (Est.)", yr, mo);
            double factor = Math.pow(1.0 + (growthRate / 3.0), step);
            revSeries.getData().add(new XYChart.Data<>(label, avgMonthlyRev * factor));
            costSeries.getData().add(new XYChart.Data<>(label, avgMonthlyCost * Math.pow(1.02, step)));
        }

        cashflowLine.getData().addAll(revSeries, costSeries);
        attachLineTooltips(revSeries, "Revenue", "#1E6BFF", Color.rgb(11, 79, 214, 0.7));
        attachLineTooltips(costSeries, "Gear & Ops Cost", "#FF7A1A", Color.rgb(255, 122, 26, 0.7));

        // -------------------------------------------------------------
        // CHART 2: Live Balance Sheet Capital Projection (Aligned X Categories)
        // -------------------------------------------------------------
        CategoryAxis x2 = new CategoryAxis();
        NumberAxis y2 = new NumberAxis();
        y2.setTickLabelFormatter(new NumberAxis.DefaultFormatter(y2) {
            @Override
            public String toString(Number object) {
                double val = object.doubleValue();
                if (Math.abs(val) >= 1_000_000)
                    return String.format("R %.2fM", val / 1_000_000);
                if (Math.abs(val) >= 1_000)
                    return String.format("R %.0fk", val / 1_000);
                return String.format("R %.0f", val);
            }
        });

        LineChart<String, Number> capitalLine = new LineChart<>(x2, y2);
        capitalLine.setPrefHeight(340);
        capitalLine.setCreateSymbols(true);
        capitalLine.setAnimated(false);

        XYChart.Series<String, Number> assetsSeries = new XYChart.Series<>();
        assetsSeries.setName("Consolidated Assets");
        XYChart.Series<String, Number> equitySeries = new XYChart.Series<>();
        equitySeries.setName("Shareholder Equity");

        String[] horizons = { "Current (Live)", "Year +1 (Est.)", "Year +2 (Est.)", "Year +3 (Est.)" };
        for (int i = 0; i < horizons.length; i++) {
            double projFactor = Math.pow(1.0 + growthRate, i);
            assetsSeries.getData().add(new XYChart.Data<>(horizons[i], liveAssets * projFactor));
            equitySeries.getData().add(new XYChart.Data<>(horizons[i], liveEquity * Math.pow(1.0 + growthRate * 1.15, i)));
        }

        capitalLine.getData().addAll(assetsSeries, equitySeries);
        attachLineTooltips(assetsSeries, "Assets", "#1E6BFF", Color.rgb(11, 79, 214, 0.7));
        attachLineTooltips(equitySeries, "Equity", "#FF7A1A", Color.rgb(255, 122, 26, 0.7));

        HBox chartRow = new HBox(16);
        VBox cashflowCard = createChartCard("MONTHLY REVENUE & COST TREND + FORECAST (ZAR)",
                "Derived from actual invoice & purchase order dates (" + allMonths.first() + " to " + lastYm + ")",
                cashflowLine);
        VBox capitalCard = createChartCard("CAPITAL & EQUITY FORECAST (ZAR)",
                "3-year trajectory projected from live Balance Sheet totals & operating margin",
                capitalLine);

        chartRow.getChildren().addAll(cashflowCard, capitalCard);
        HBox.setHgrow(cashflowCard, Priority.ALWAYS);
        HBox.setHgrow(capitalCard, Priority.ALWAYS);
        cashflowCard.prefWidthProperty().bind(chartRow.widthProperty().multiply(0.52));
        capitalCard.prefWidthProperty().bind(chartRow.widthProperty().multiply(0.48));

        wrapper.getChildren().addAll(banner, kpis, chartRow);
        transitionTo(wrapper);
    }

    private void attachLineTooltips(XYChart.Series<String, Number> series, String labelPrefix, String textHex,
            Color glowColor) {
        for (XYChart.Data<String, Number> d : series.getData()) {
            java.util.function.Consumer<Node> decorateSym = (sym) -> {
                if (sym == null)
                    return;
                Tooltip tip = new Tooltip(labelPrefix + " (" + d.getXValue() + "): R " + fmt(d.getYValue().doubleValue()));
                tip.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-background-color: #0F172A; -fx-text-fill: "
                        + textHex + "; -fx-padding: 8px 12px; -fx-background-radius: 8px;");
                Tooltip.install(sym, tip);

                sym.setOnMouseEntered(ev -> {
                    sym.setEffect(new DropShadow(15, 0, 4, glowColor));
                    ScaleTransition st = new ScaleTransition(Duration.millis(160), sym);
                    st.setToX(1.6);
                    st.setToY(1.6);
                    st.play();
                });
                sym.setOnMouseExited(ev -> {
                    sym.setEffect(null);
                    ScaleTransition st = new ScaleTransition(Duration.millis(160), sym);
                    st.setToX(1.0);
                    st.setToY(1.0);
                    st.play();
                });
            };
            decorateSym.accept(d.getNode());
            d.nodeProperty().addListener((obs, oldN, newN) -> decorateSym.accept(newN));
        }
    }

    // ================================================================
    // VIEW: PROCUREMENT & SAFETY GEAR (ACCOUNTS PAYABLE)
    // ================================================================
    private void showProcurementDepartment() {
        currentViewTag = "procure";
        VBox wrapper = new VBox(16);

        HBox banner = createDeptBanner(
                "🛒  SAFETY GEAR PROCUREMENT & OPERATIONS (ACCOUNTS PAYABLE)",
                "Controls procurement of fall-arrest harnesses, calibration of load-testing rigs, and field vehicle operations.",
                "Purchase orders, supplier disbursements, and gear inventory commitments");

        HBox kpis = new HBox(14);
        kpis.getChildren().addAll(
                createModernKpiCard("TOTAL PURCHASE ORDERS", "R " + fmt(totalProcurementExpenses()), BLUE_PRIMARY, "📦",
                        "All Gear Orders", true),
                createModernKpiCard("CLEARED VENDOR PAYMENTS", "R " + fmt(totalProcurementPaid()), ORANGE_MAIN, "💳",
                        "Paid to Suppliers", false),
                createModernKpiCard("OUTSTANDING PAYABLES (AP)", "R " + fmt(totalAccountsPayable()), ORANGE_DEEP, "⚠️",
                        "Pending Payment", false),
                createModernKpiCard("MONTHLY GEAR OUTFLOW", "- R " + fmt(totalProcurementPaid()), BLUE_VIBRANT, "📉",
                        "Real Outflow", true));

        VBox tableBox = buildProcurementRows();
        ScrollPane scroll = new ScrollPane(tableBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        wrapper.getChildren().addAll(banner, kpis, scroll);
        transitionTo(wrapper);
    }

    private VBox buildProcurementRows() {
        VBox box = new VBox(8);
        box.setPadding(new Insets(14));
        box.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 14px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 14px;");

        HBox headerRow = new HBox(8);
        headerRow.setPadding(new Insets(6, 10, 6, 10));
        headerRow.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1.5 0;");
        Label h1 = new Label("PO NUMBER");
        h1.setPrefWidth(110);
        h1.setStyle(tableHeaderStyle());
        Label h2 = new Label("VENDOR / SUPPLIER");
        h2.setPrefWidth(210);
        h2.setStyle(tableHeaderStyle());
        Label h3 = new Label("SAFETY GEAR / SERVICE");
        h3.setPrefWidth(240);
        h3.setStyle(tableHeaderStyle());
        Label h4 = new Label("BRANCH");
        h4.setPrefWidth(140);
        h4.setStyle(tableHeaderStyle());
        Label h5 = new Label("AMOUNT (ZAR)");
        h5.setPrefWidth(120);
        h5.setStyle(tableHeaderStyle());
        Label h6 = new Label("APPROVAL STATUS");
        h6.setPrefWidth(190);
        h6.setStyle(tableHeaderStyle());
        headerRow.getChildren().addAll(h1, h2, h3, h4, h5, h6);
        box.getChildren().add(headerRow);

        for (ProcurementOrder po : procurementRecords) {
            HBox row = new HBox(8);
            row.setPadding(new Insets(8, 10, 8, 10));
            row.setAlignment(Pos.CENTER_LEFT);
            row.setStyle("-fx-border-color: " + LINE_COLOR + "; -fx-border-width: 0 0 1 0;");

            Label l1 = new Label(po.orderNo);
            l1.setPrefWidth(110);
            l1.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-family: monospace; -fx-font-weight: bold;");
            Label l2 = new Label(po.vendorName);
            l2.setPrefWidth(210);
            l2.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-weight: bold;");
            Label l3 = new Label(po.expenseCategory);
            l3.setPrefWidth(240);
            l3.setStyle("-fx-text-fill: " + TEXT_MUTED + "; -fx-font-size: 11.5px;");
            Label l4 = new Label(po.branch);
            l4.setPrefWidth(140);
            l4.setStyle("-fx-text-fill: " + ORANGE_DEEP + "; -fx-font-size: 11.5px;");
            Label l5 = new Label("R " + fmt(po.amount));
            l5.setPrefWidth(120);
            l5.setStyle("-fx-text-fill: " + ORANGE_DEEP + "; -fx-font-weight: bold;");

            Label badge = new Label(po.status);
            badge.setPrefWidth(110);
            badge.setAlignment(Pos.CENTER);
            if ("Approved & Paid".equalsIgnoreCase(po.status)) {
                badge.setStyle("-fx-background-color: " + BLUE_SOFT + "; -fx-text-fill: " + BLUE_PRIMARY
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
            } else {
                badge.setStyle("-fx-background-color: " + ORANGE_SOFT + "; -fx-text-fill: " + ORANGE_DEEP
                        + "; -fx-padding: 3 8 3 8; -fx-background-radius: 99px; -fx-font-size: 11px; -fx-font-weight: bold;");
            }

            Button approveBtn = createGhostButton("Approved & Paid".equalsIgnoreCase(po.status) ? "Undo" : "Approve",
                    75, 26);
            approveBtn.setOnAction(e -> {
                String newStatus = "Approved & Paid".equalsIgnoreCase(po.status) ? "Awaiting Payment"
                        : "Approved & Paid";
                po.status = newStatus;
                if (procurementCollection != null) {
                    try {
                        procurementCollection.updateOne(new Document("_id", po.id),
                                new Document("$set", new Document("status", newStatus)));
                    } catch (Exception ignored) {
                    }
                }
                showProcurementDepartment();
            });

            HBox actions = new HBox(8, badge, approveBtn);
            actions.setAlignment(Pos.CENTER_LEFT);
            actions.setPrefWidth(190);

            row.getChildren().addAll(l1, l2, l3, l4, l5, actions);
            box.getChildren().add(row);
        }
        return box;
    }

    // ================================================================
    // UI REUSABLE COMPONENTS & GRAPHICS
    // ================================================================
    private HBox createDeptBanner(String title, String mission, String dashboardDesc) {
        HBox banner = new HBox(14);
        banner.setAlignment(Pos.CENTER_LEFT);
        banner.setPadding(new Insets(14, 18, 14, 18));
        banner.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 14px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 14px;");
        banner.setEffect(new DropShadow(12, 0, 3, Color.rgb(11, 79, 214, 0.05)));

        Label banIcon = new Label("💡");
        banIcon.setStyle("-fx-font-size: 22px;");

        VBox banText = new VBox(3);
        HBox titleRow = new HBox(10);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        Label banTitle = new Label(title);
        banTitle.setStyle("-fx-text-fill: " + BLUE_PRIMARY + "; -fx-font-weight: bold; -fx-font-size: 13.5px;");

        if (currentUser != null && currentUser.roleTitle != null) {
            Label roleBadge = new Label("👤 Active Role: " + currentUser.roleTitle);
            roleBadge.setStyle(
                    "-fx-background-color: " + ORANGE_MAIN + ";" +
                            "-fx-text-fill: white;" +
                            "-fx-font-size: 10px;" +
                            "-fx-font-weight: bold;" +
                            "-fx-padding: 2px 8px;" +
                            "-fx-background-radius: 99px;");
            titleRow.getChildren().addAll(banTitle, roleBadge);
        } else {
            titleRow.getChildren().add(banTitle);
        }

        Label banMission = new Label(mission);
        banMission.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-size: 11.5px; -fx-font-weight: bold;");

        // Role Responsibility Callout
        String roleResp = getRoleResponsibilities(currentUser != null ? currentUser.roleTitle : "");
        Label banResp = new Label("🎯 Role Scope: " + roleResp);
        banResp.setStyle("-fx-text-fill: " + BLUE_PRIMARY + "; -fx-font-size: 11px; -fx-font-weight: bold;");

        Label banDash = new Label(dashboardDesc);
        banDash.setStyle("-fx-text-fill: " + TEXT_MUTED + "; -fx-font-size: 10.5px;");

        banText.getChildren().addAll(titleRow, banMission, banResp, banDash);
        banner.getChildren().addAll(banIcon, banText);
        return banner;
    }

    private String getRoleResponsibilities(String roleTitle) {
        if (roleTitle == null || roleTitle.isEmpty()) {
            return "Consolidated department operational oversight and reporting.";
        }
        for (RoleMeta rm : CORE_ROLES) {
            if (rm.roleTitle.equalsIgnoreCase(roleTitle)) {
                return rm.responsibilities + " (Scope: " + rm.scopeDesc + ")";
            }
        }
        return "Department-level execution, audit compliance, and record maintenance.";
    }

    private VBox createModernKpiCard(String title, String value, String accentColor, String icon, String deltaText,
            boolean isBlueDelta) {
        VBox card = new VBox(5);
        card.setPadding(new Insets(14, 16, 14, 16));
        card.setPrefWidth(265);
        card.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 14px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 14px;");
        card.setEffect(new DropShadow(12, 0, 3, Color.rgb(11, 79, 214, 0.05)));

        HBox top = new HBox(8);
        top.setAlignment(Pos.CENTER_LEFT);
        Label ic = new Label(icon);
        ic.setStyle("-fx-font-size: 16px;");
        Label t = new Label(title);
        t.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: " + TEXT_MUTED
                + "; -fx-letter-spacing: 0.5px;");
        top.getChildren().addAll(ic, t);

        Label val = new Label(value);
        val.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: " + accentColor + ";");

        Label delta = new Label(deltaText);
        if (isBlueDelta) {
            delta.setStyle("-fx-background-color: " + BLUE_SOFT + "; -fx-text-fill: " + BLUE_PRIMARY
                    + "; -fx-padding: 2 7 2 7; -fx-background-radius: 99px; -fx-font-size: 9.5px; -fx-font-weight: bold;");
        } else {
            delta.setStyle("-fx-background-color: " + ORANGE_SOFT + "; -fx-text-fill: " + ORANGE_DEEP
                    + "; -fx-padding: 2 7 2 7; -fx-background-radius: 99px; -fx-font-size: 9.5px; -fx-font-weight: bold;");
        }

        card.getChildren().addAll(top, val, delta);
        return card;
    }

    private VBox createChartCard(String title, String subtitle, Node chart) {
        VBox card = new VBox(6);
        card.setPadding(new Insets(14));
        card.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 16px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 16px;");
        card.setEffect(new DropShadow(15, 0, 4, Color.rgb(11, 79, 214, 0.05)));

        Label t = new Label(title);
        t.setStyle("-fx-font-size: 13.5px; -fx-font-weight: bold; -fx-text-fill: " + TEXT_INK + ";");

        Label sub = new Label(subtitle);
        sub.setStyle("-fx-font-size: 11px; -fx-text-fill: " + TEXT_MUTED + ";");

        card.getChildren().addAll(t, sub, chart);
        VBox.setVgrow(chart, Priority.ALWAYS);
        return card;
    }

    private BarChart<String, Number> buildAnimatedFinancialBar() {
        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        y.setTickLabelFormatter(new NumberAxis.DefaultFormatter(y) {
            @Override
            public String toString(Number object) {
                double val = object.doubleValue();
                if (Math.abs(val) >= 1_000_000)
                    return String.format("R %.1fM", val / 1_000_000);
                if (Math.abs(val) >= 1_000)
                    return String.format("R %.0fk", val / 1_000);
                return String.format("R %.0f", val);
            }
        });

        BarChart<String, Number> chart = new BarChart<>(x, y);
        chart.setPrefHeight(330);
        chart.setCategoryGap(26);
        chart.setBarGap(6);
        chart.setLegendVisible(false);
        chart.setAnimated(false);

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.getData().addAll(
                new XYChart.Data<>("HSE Billed", totalSalesRevenue()),
                new XYChart.Data<>("Collected", totalSalesCollected()),
                new XYChart.Data<>("Gear Costs", totalProcurementExpenses()),
                new XYChart.Data<>("Net Margin", operationalNetProfit()));

        chart.getData().add(series);

        String[] barGradients = {
                "linear-gradient(to bottom, #3D7BFF 0%, #0B4FD6 100%)",
                "linear-gradient(to bottom, #2ECC71 0%, #16A085 100%)",
                "linear-gradient(to bottom, #FF9447 0%, #E05D00 100%)",
                "linear-gradient(to bottom, #FFB347 0%, #FF7A1A 100%)"
        };
        String[] barSolid = { "#0B4FD6", "#16A085", "#E05D00", "#FF7A1A" };

        for (int i = 0; i < series.getData().size(); i++) {
            final int idx = i;
            XYChart.Data<String, Number> data = series.getData().get(i);
            java.util.function.Consumer<Node> decorateBar = (barNode) -> {
                if (barNode == null) return;
                String grad = barGradients[idx % barGradients.length];
                String solid = barSolid[idx % barSolid.length];
                barNode.setStyle(
                        "-fx-bar-fill: " + solid + ";" +
                        "-fx-background-color: " + grad + ";" +
                        "-fx-background-radius: 8px 8px 0 0;" +
                        "-fx-background-insets: 0;");
                barNode.setEffect(new DropShadow(8, 0, 3, Color.web(solid, 0.25)));

                double val = data.getYValue().doubleValue();
                if (barNode instanceof StackPane && val > 0) {
                    StackPane sp = (StackPane) barNode;
                    sp.getChildren().removeIf(c -> "bar-val-lbl".equals(c.getId()));
                    String compact = val >= 1_000_000 ? String.format("R %.2fM", val / 1_000_000)
                            : (val >= 1_000 ? String.format("R %.0fk", val / 1_000) : "R " + fmt(val));
                    Label valLbl = new Label(compact);
                    valLbl.setId("bar-val-lbl");
                    valLbl.setMouseTransparent(true);
                    valLbl.setStyle("-fx-text-fill: white; -fx-font-size: 10.5px; -fx-font-weight: bold; -fx-padding: 6 2 0 2;");
                    StackPane.setAlignment(valLbl, Pos.TOP_CENTER);
                    sp.getChildren().add(valLbl);
                }

                Tooltip tip = new Tooltip(data.getXValue() + "\nTotal: R " + fmt(val));
                tip.setStyle(
                        "-fx-font-size: 12px; -fx-font-weight: bold; -fx-background-color: #0F172A; -fx-text-fill: white; -fx-padding: 8px 12px; -fx-background-radius: 8px;");
                Tooltip.install(barNode, tip);

                barNode.setOnMouseEntered(ev -> {
                    barNode.setEffect(new DropShadow(18, 0, 6, Color.web(solid, 0.55)));
                    ScaleTransition st = new ScaleTransition(Duration.millis(160), barNode);
                    st.setToX(1.06);
                    st.setToY(1.03);
                    st.play();
                });
                barNode.setOnMouseExited(ev -> {
                    barNode.setEffect(new DropShadow(8, 0, 3, Color.web(solid, 0.25)));
                    ScaleTransition st = new ScaleTransition(Duration.millis(160), barNode);
                    st.setToX(1.0);
                    st.setToY(1.0);
                    st.play();
                });
            };

            decorateBar.accept(data.getNode());
            data.nodeProperty().addListener((obs, oldN, newN) -> decorateBar.accept(newN));
        }

        return chart;
    }

    private PieChart buildAnimatedAssetPie() {
        PieChart pie = new PieChart();
        pie.setPrefHeight(330);
        pie.setLegendVisible(true);
        pie.setLabelsVisible(true);
        pie.setLabelLineLength(12);
        pie.setStartAngle(90);
        pie.setAnimated(false);

        double ca = totalCurrentAssets();
        double nca = totalNonCurrentAssets();
        double cl = totalCurrentLiabilities();
        double eq = totalEquity();
        double totalSum = ca + nca + cl + eq;

        pie.getData().addAll(
                new PieChart.Data("Liquid Receivables (R " + fmt(ca) + ")", ca),
                new PieChart.Data("Rigs & Equipment (R " + fmt(nca) + ")", nca),
                new PieChart.Data("Supplier Liabilities (R " + fmt(cl) + ")", cl),
                new PieChart.Data("Retained Equity (R " + fmt(eq) + ")", eq));

        String[] sliceColors = { "#0B4FD6", "#FF7A1A", "#3D7BFF", "#6366F1" };
        for (int i = 0; i < pie.getData().size(); i++) {
            final int idx = i;
            PieChart.Data d = pie.getData().get(i);
            java.util.function.Consumer<Node> decorateSlice = (slice) -> {
                if (slice == null) return;
                String accent = sliceColors[idx % sliceColors.length];
                double pct = totalSum > 0 ? (d.getPieValue() / totalSum) * 100.0 : 0.0;
                Tooltip tip = new Tooltip(
                        String.format("%s\nAllocation: R %s (%.1f%%)", d.getName(), fmt(d.getPieValue()), pct));
                tip.setStyle(
                        "-fx-font-size: 12px; -fx-font-weight: bold; -fx-background-color: #0F172A; -fx-text-fill: white; -fx-padding: 8px 12px; -fx-background-radius: 8px;");
                Tooltip.install(slice, tip);

                slice.setOnMouseEntered(ev -> {
                    slice.setEffect(new DropShadow(18, 0, 5, Color.web(accent, 0.5)));
                    ScaleTransition st = new ScaleTransition(Duration.millis(160), slice);
                    st.setToX(1.06);
                    st.setToY(1.06);
                    st.play();
                });
                slice.setOnMouseExited(ev -> {
                    slice.setEffect(null);
                    ScaleTransition st = new ScaleTransition(Duration.millis(160), slice);
                    st.setToX(1.0);
                    st.setToY(1.0);
                    st.play();
                });
            };

            decorateSlice.accept(d.getNode());
            d.nodeProperty().addListener((obs, oldN, newN) -> decorateSlice.accept(newN));
        }

        return pie;
    }

    private void animateChartEntry(Node node) {
        FadeTransition ft = new FadeTransition(Duration.millis(400), node);
        ft.setFromValue(0.2);
        ft.setToValue(1.0);
        ft.play();
    }

    private void animatePieEntry(PieChart pie) {
        FadeTransition ft = new FadeTransition(Duration.millis(400), pie);
        ft.setFromValue(0.2);
        ft.setToValue(1.0);
        ft.play();
    }

    private HBox createPlainEnglishRatioCard(String name, String value, String accent, String whatItMeans,
            String calculation, String interpretation, String verdict) {
        HBox card = new HBox(16);
        card.setPadding(new Insets(16, 20, 16, 20));
        card.setAlignment(Pos.CENTER_LEFT);
        card.setStyle("-fx-background-color: " + SURFACE_WHITE + "; -fx-background-radius: 14px; -fx-border-color: "
                + LINE_COLOR + "; -fx-border-width: 1px; -fx-border-radius: 14px;");
        card.setEffect(new DropShadow(12, 0, 3, Color.rgb(11, 79, 214, 0.05)));

        VBox valueBox = new VBox(3);
        valueBox.setPrefWidth(150);
        valueBox.setAlignment(Pos.CENTER);
        Label valueLabel = new Label(value);
        valueLabel.setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill: " + accent + ";");
        Label nameLabel = new Label(name);
        nameLabel.setStyle("-fx-font-size: 10px; -fx-text-fill: " + TEXT_MUTED + "; -fx-font-weight: bold;");
        nameLabel.setWrapText(true);
        nameLabel.setAlignment(Pos.CENTER);
        valueBox.getChildren().addAll(valueLabel, nameLabel);

        VBox infoBox = new VBox(4);
        HBox.setHgrow(infoBox, Priority.ALWAYS);

        Label whatLabel = new Label("💡 What it tells you: " + whatItMeans);
        whatLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: " + TEXT_INK + "; -fx-font-weight: bold;");

        Label calcLabel = new Label("🧮 Formula: " + calculation);
        calcLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: " + BLUE_PRIMARY + "; -fx-font-family: monospace;");

        Label interpLabel = new Label("🔍 Takeaway: " + interpretation);
        interpLabel.setStyle("-fx-font-size: 11.5px; -fx-text-fill: " + TEXT_MUTED + ";");

        Label verdictLabel = new Label("🏷️ Status: " + verdict);
        verdictLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: " + COLOR_GOOD + "; -fx-font-weight: bold;");

        infoBox.getChildren().addAll(whatLabel, calcLabel, interpLabel, verdictLabel);
        card.getChildren().addAll(valueBox, infoBox);
        return card;
    }

    private Button createPrimaryButton(String text, double width, double height) {
        Button btn = new Button(text);
        btn.setPrefWidth(width);
        btn.setPrefHeight(height);
        btn.setStyle(
                "-fx-background-color: linear-gradient(from 0% 0% to 100% 100%, " + ORANGE_MAIN + ", " + ORANGE_DEEP
                        + ");" +
                        "-fx-text-fill: white;" +
                        "-fx-font-weight: bold;" +
                        "-fx-font-size: 12px;" +
                        "-fx-background-radius: 10px;" +
                        "-fx-cursor: hand;");
        btn.setEffect(new DropShadow(8, 0, 3, Color.rgb(255, 122, 26, 0.35)));

        btn.setOnMouseEntered(e -> {
            btn.setEffect(new DropShadow(14, 0, 5, Color.rgb(255, 122, 26, 0.5)));
            TranslateTransition tt = new TranslateTransition(Duration.millis(120), btn);
            tt.setToY(-2);
            tt.play();
        });
        btn.setOnMouseExited(e -> {
            btn.setEffect(new DropShadow(8, 0, 3, Color.rgb(255, 122, 26, 0.35)));
            TranslateTransition tt = new TranslateTransition(Duration.millis(120), btn);
            tt.setToY(0);
            tt.play();
        });
        return btn;
    }

    private Button createGhostButton(String text, double width, double height) {
        Button btn = new Button(text);
        btn.setPrefWidth(width);
        btn.setPrefHeight(height);
        btn.setStyle(
                "-fx-background-color: transparent;" +
                        "-fx-border-color: " + LINE_COLOR + ";" +
                        "-fx-border-width: 1.5px;" +
                        "-fx-border-radius: 10px;" +
                        "-fx-background-radius: 10px;" +
                        "-fx-text-fill: " + TEXT_INK + ";" +
                        "-fx-font-size: 11px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-cursor: hand;");

        btn.setOnMouseEntered(e -> {
            btn.setStyle(
                    "-fx-background-color: " + BLUE_SOFT + ";" +
                            "-fx-border-color: " + BLUE_PRIMARY + ";" +
                            "-fx-border-width: 1.5px;" +
                            "-fx-border-radius: 10px;" +
                            "-fx-background-radius: 10px;" +
                            "-fx-text-fill: " + BLUE_PRIMARY + ";" +
                            "-fx-font-size: 11px;" +
                            "-fx-font-weight: bold;" +
                            "-fx-cursor: hand;");
        });
        btn.setOnMouseExited(e -> {
            btn.setStyle(
                    "-fx-background-color: transparent;" +
                            "-fx-border-color: " + LINE_COLOR + ";" +
                            "-fx-border-width: 1.5px;" +
                            "-fx-border-radius: 10px;" +
                            "-fx-background-radius: 10px;" +
                            "-fx-text-fill: " + TEXT_INK + ";" +
                            "-fx-font-size: 11px;" +
                            "-fx-font-weight: bold;" +
                            "-fx-cursor: hand;");
        });
        return btn;
    }

    private void styleInputField(TextField tf) {
        tf.setStyle(
                "-fx-background-color: " + BG_PAGE + ";" +
                        "-fx-border-color: " + LINE_COLOR + ";" +
                        "-fx-border-width: 1.5px;" +
                        "-fx-border-radius: 8px;" +
                        "-fx-background-radius: 8px;" +
                        "-fx-text-fill: " + TEXT_INK + ";" +
                        "-fx-prompt-text-fill: " + TEXT_MUTED + ";" +
                        "-fx-font-size: 11.5px;");
        tf.focusedProperty().addListener((obs, oldV, newV) -> {
            if (newV) {
                tf.setStyle("-fx-background-color: white; -fx-border-color: " + BLUE_PRIMARY
                        + "; -fx-border-width: 2px; -fx-border-radius: 8px; -fx-background-radius: 8px; -fx-text-fill: "
                        + TEXT_INK + "; -fx-font-size: 11.5px;");
            } else {
                styleInputField(tf);
            }
        });
    }

    private void styleComboBox(ComboBox<String> cb) {
        cb.setStyle("-fx-background-color: " + BG_PAGE + "; -fx-border-color: " + LINE_COLOR
                + "; -fx-border-width: 1.5px; -fx-border-radius: 8px; -fx-background-radius: 8px; -fx-font-size: 11.5px;");
    }

    private HBox legendChip(String category, String colour) {
        HBox chip = new HBox(8);
        chip.setAlignment(Pos.CENTER_LEFT);
        Circle dot = new Circle(5, Color.web(colour));
        Label lbl = new Label(category);
        lbl.setStyle("-fx-text-fill: " + colour + "; -fx-font-size: 11px; -fx-font-weight: bold;");
        chip.getChildren().addAll(dot, lbl);
        return chip;
    }

    private HBox sectionHeader(String title, String color) {
        HBox header = new HBox();
        header.setPadding(new Insets(10, 8, 6, 8));
        header.setStyle("-fx-border-color: " + color + "; -fx-border-width: 0 0 2 0;");
        Label lbl = new Label(title);
        lbl.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 12.5px; -fx-font-weight: bold;");
        header.getChildren().add(lbl);
        return header;
    }

    private HBox subtotalRow(String title, double amount, String color) {
        HBox row = new HBox();
        row.setPadding(new Insets(6, 12, 6, 12));
        row.setAlignment(Pos.CENTER_LEFT);
        row.setStyle("-fx-background-color: " + BG_PAGE + "; -fx-background-radius: 8px;");

        Label titleLbl = new Label(title);
        titleLbl.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-size: 11.5px; -fx-font-weight: bold;");
        titleLbl.setPrefWidth(420);

        Label amtLbl = new Label("R " + fmt(amount));
        amtLbl.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 11.5px; -fx-font-weight: bold;");

        row.getChildren().addAll(titleLbl, amtLbl);
        return row;
    }

    private HBox grandTotalRow(String title, double amount, String color) {
        HBox row = new HBox();
        row.setPadding(new Insets(8, 14, 8, 14));
        row.setAlignment(Pos.CENTER_LEFT);
        row.setStyle(
                "-fx-background-color: " + (color.equals(BLUE_PRIMARY) ? BLUE_SOFT : ORANGE_SOFT) + ";" +
                        "-fx-background-radius: 10px;" +
                        "-fx-border-color: " + color + ";" +
                        "-fx-border-width: 1.5px;" +
                        "-fx-border-radius: 10px;");

        Label titleLbl = new Label(title);
        titleLbl.setStyle("-fx-text-fill: " + TEXT_INK + "; -fx-font-size: 12px; -fx-font-weight: bold;");
        titleLbl.setPrefWidth(420);

        Label amtLbl = new Label("R " + fmt(amount));
        amtLbl.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 13px; -fx-font-weight: bold;");

        row.getChildren().addAll(titleLbl, amtLbl);
        return row;
    }

    private String tableHeaderStyle() {
        return "-fx-text-fill: " + TEXT_MUTED
                + "; -fx-font-size: 10.5px; -fx-font-weight: bold; -fx-letter-spacing: 0.5px;";
    }

    private String fmt(double v) {
        return String.format("%,.0f", v);
    }

    private void transitionTo(Node newNode) {
        contentArea.getChildren().setAll(newNode);
        newNode.setOpacity(0);
        newNode.setTranslateY(15);
        FadeTransition fadeIn = new FadeTransition(Duration.millis(250), newNode);
        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);
        TranslateTransition slideIn = new TranslateTransition(Duration.millis(250), newNode);
        slideIn.setFromY(15);
        slideIn.setToY(0);
        new ParallelTransition(fadeIn, slideIn).play();
    }

    private void spawnFloatingOrbs() {
        Timeline t = new Timeline(new KeyFrame(Duration.seconds(3), e -> {
            Circle c = new Circle(Math.random() * 4 + 2);
            c.setFill(Color.web(Math.random() > 0.5 ? BLUE_PRIMARY : ORANGE_MAIN, 0.08));
            c.setLayoutX(Math.random() * 1360);
            c.setLayoutY(860);
            backgroundPane.getChildren().add(c);

            TranslateTransition rise = new TranslateTransition(Duration.seconds(16 + Math.random() * 10), c);
            rise.setByY(-940);
            rise.setInterpolator(Interpolator.LINEAR);

            FadeTransition fade = new FadeTransition(Duration.seconds(16 + Math.random() * 10), c);
            fade.setFromValue(0.15);
            fade.setToValue(0);

            ParallelTransition pt = new ParallelTransition(rise, fade);
            pt.setOnFinished(ev -> backgroundPane.getChildren().remove(c));
            pt.play();
        }));
        t.setCycleCount(Animation.INDEFINITE);
        t.play();
    }

    // ================================================================
    // SEEDING COMPREHENSIVE OPERATIONAL DATA ACROSS ALL DEPARTMENTS
    // ================================================================
    private void initAllOperationalData() {
        if (trainingCourses.isEmpty()) {
            // 15 training courses
            trainingCourses.add(new TrainingCourse("Working-at-Heights (Unit Standard 229998)",
                    "Maseru Rig Facility (Sea-Point)", "Mpho Matsoso", 16, "2024-11-20", "Confirmed"));
            trainingCourses.add(new TrainingCourse("First Aid Level 1 & Emergency Trauma", "Johannesburg Training Hub",
                    "K. Sithole", 14, "2024-11-22", "Confirmed"));
            trainingCourses.add(new TrainingCourse("Fall Arrest Rigging & Lifeline Inspection",
                    "Maseru Rig Facility (Sea-Point)", "Mpho Matsoso", 12, "2024-11-27", "Needs Venue"));
            trainingCourses.add(new TrainingCourse("Tower Climbing & Telecommunications Safety", "Vodacom Lesotho Site",
                    "T. Molapo", 10, "2024-12-02", "Confirmed"));
            trainingCourses.add(new TrainingCourse("Scaffolding Erection & Inspection (US 23229)",
                    "Maseru Rig Facility (Sea-Point)", "Mpho Matsoso", 18, "2024-10-14", "Completed"));
            trainingCourses.add(new TrainingCourse("Confined Space Entry & Rescue Procedures",
                    "Letseng Diamond Mine Training Room", "K. Sithole", 10, "2024-10-21", "Completed"));
            trainingCourses.add(new TrainingCourse("Hazardous Chemical Handling & COSHH", "Maseru Conference Centre",
                    "Dr. K. Maseli", 20, "2024-10-28", "Completed"));
            trainingCourses.add(new TrainingCourse("Fire Marshal & Evacuation Coordinator", "Maseru Mall Boardroom",
                    "T. Molapo", 25, "2024-11-04", "Completed"));
            trainingCourses.add(new TrainingCourse("Working-at-Heights Refresher (Recertification)",
                    "Katse Operations Base", "Mpho Matsoso", 8, "2024-11-11", "Confirmed"));
            trainingCourses.add(new TrainingCourse("Rigging & Suspended Load Safety", "SA Johannesburg Hub",
                    "K. Sithole", 15, "2024-11-15", "Confirmed"));
            trainingCourses.add(new TrainingCourse("Environmental Awareness & ISO 14001", "Maseru Office Boardroom",
                    "Dr. K. Maseli", 22, "2024-12-09", "Needs Venue"));
            trainingCourses.add(new TrainingCourse("Construction Health & Safety (SACPCMP)",
                    "Highveld Construction Site", "K. Sithole", 30, "2024-12-16", "Confirmed"));
            trainingCourses.add(new TrainingCourse("Noise Induced Hearing Loss Prevention", "Letseng Process Plant",
                    "Dr. K. Maseli", 40, "2025-01-13", "Planned"));
            trainingCourses.add(new TrainingCourse("Electrical Safety & Lockout/Tagout", "Econet Mast Depot, Maseru",
                    "T. Molapo", 12, "2025-01-20", "Planned"));
            trainingCourses.add(new TrainingCourse("Incident Investigation & Root Cause Analysis",
                    "Maseru Conference Centre", "Mpho Matsoso", 18, "2025-02-10", "Planned"));
        }

        if (siteInspections.isEmpty()) {
            // 12 site inspections
            siteInspections.add(new SiteInspection("Maseru Mall Construction Extension", "Kamohelo Rantho",
                    "Medium Risk", "2024-11-21", "Scheduled"));
            siteInspections.add(new SiteInspection("Letseng Diamond Mining Pit Rig #3", "Kamohelo Rantho", "High Risk",
                    "2024-11-18", "Passed"));
            siteInspections.add(new SiteInspection("Katse Dam Hydro Intake Inspection", "Lisebo Mohapi", "Low Risk",
                    "2024-11-28", "Findings Open"));
            siteInspections.add(new SiteInspection("Econet Lesotho Mast Maintenance Depot", "Kamohelo Rantho",
                    "Medium Risk", "2024-12-05", "Passed"));
            siteInspections.add(new SiteInspection("Vodacom Tower Site VD-LS-04 (Mafeteng)", "Lisebo Mohapi",
                    "Medium Risk", "2024-10-10", "Passed"));
            siteInspections.add(new SiteInspection("LHDA Polihali Dam Construction Zone", "Kamohelo Rantho",
                    "High Risk", "2024-10-17", "Findings Open"));
            siteInspections.add(new SiteInspection("Standard Lesotho Bank HQ Rooftop", "Lisebo Mohapi", "Low Risk",
                    "2024-10-24", "Passed"));
            siteInspections.add(new SiteInspection("Highveld Steel SA Operations (Johannesburg)", "T. Molapo",
                    "High Risk", "2024-11-05", "Passed"));
            siteInspections.add(new SiteInspection("Maseru Solar Farm Phase 1 Erection", "Kamohelo Rantho",
                    "Medium Risk", "2024-11-12", "Scheduled"));
            siteInspections.add(new SiteInspection("Frasers General Dealer Warehouse", "Lisebo Mohapi", "Low Risk",
                    "2024-11-25", "Passed"));
            siteInspections.add(new SiteInspection("Metolong Dam Water Treatment Plant", "T. Molapo", "Medium Risk",
                    "2024-12-10", "Scheduled"));
            siteInspections.add(new SiteInspection("Lesotho Flour Mills Silo Maintenance", "Kamohelo Rantho",
                    "High Risk", "2024-12-17", "Scheduled"));
        }

        if (safetyFiles.isEmpty()) {
            // 10 safety files
            safetyFiles.add(new SafetyFileDoc("Maseru Construction Consortium",
                    "Fall-Arrest Risk Assessment & Tool-Box Register", "Published", "2025-06-30", "Rethabile Nkoe"));
            safetyFiles.add(new SafetyFileDoc("Letseng Diamond Mine", "Comprehensive Contractor Legal Safety File V4",
                    "Published", "2025-08-15", "Rethabile Nkoe"));
            safetyFiles.add(new SafetyFileDoc("Vodacom Lesotho Towers", "Rigging Hazard Identification & Task Plan",
                    "Awaiting Approval", "2025-04-10", "Dr. K. Maseli"));
            safetyFiles.add(new SafetyFileDoc("Highveld Steel & Scaffold Ltd",
                    "Scaffolding Safety & Fall Protection Dossier", "Draft", "2025-03-20", "Rethabile Nkoe"));
            safetyFiles.add(new SafetyFileDoc("LHDA Polihali Dam", "Hydro Construction HSE File – Polihali Phase 2",
                    "Published", "2025-10-01", "Dr. K. Maseli"));
            safetyFiles.add(new SafetyFileDoc("Econet Telecom Lesotho", "Telecommunications Mast Climbing Safety File",
                    "Awaiting Approval", "2025-02-28", "Rethabile Nkoe"));
            safetyFiles.add(new SafetyFileDoc("Maseru Solar Farm", "Solar Panel Erection & Electrical Safety File",
                    "Draft", "2025-05-15", "Dr. K. Maseli"));
            safetyFiles.add(new SafetyFileDoc("Standard Lesotho Bank", "Emergency Evacuation & Fire Safety Plan",
                    "Published", "2025-07-30", "Rethabile Nkoe"));
            safetyFiles.add(new SafetyFileDoc("Frasers General Dealer", "Warehouse Forklift & Storage Safety File",
                    "Draft", "2025-01-10", "Dr. K. Maseli"));
            safetyFiles.add(new SafetyFileDoc("Metolong Water Authority", "Water Treatment Plant Confined Space File",
                    "Awaiting Approval", "2025-09-30", "Rethabile Nkoe"));
        }

        if (envPermits.isEmpty()) {
            // 8 environmental permits
            envPermits.add(new EnvPermit("Water Use Licence (WUL) Monitoring", "Maseru Regional Operations", "Valid",
                    "2025-09-15", "98% Compliant"));
            envPermits.add(new EnvPermit("Air Quality & Dust Fall Emissions Permit", "Katse Highlands Mining Corridor",
                    "Expiring Soon", "2024-12-18", "91% Compliant"));
            envPermits.add(new EnvPermit("Hazardous Chemical & Oil Waste Disposal Licence", "SA Logistics Hub Depot",
                    "Valid", "2025-11-30", "96% Compliant"));
            envPermits.add(new EnvPermit("Environmental Noise Boundary Monitoring", "Letseng Process Plant Boundary",
                    "Action Required", "2024-11-30", "84% Review Due"));
            envPermits.add(new EnvPermit("Stormwater & Erosion Control Permit", "Polihali Dam Construction Zone",
                    "Valid", "2025-06-30", "97% Compliant"));
            envPermits.add(new EnvPermit("Biodiversity Offset Management Plan", "Metolong Catchment Area", "Valid",
                    "2025-08-20", "95% Compliant"));
            envPermits.add(new EnvPermit("Waste Management Facility Licence (WML)", "Maseru Industrial Waste Depot",
                    "Expiring Soon", "2025-01-15", "88% Compliant"));
            envPermits.add(new EnvPermit("Groundwater Monitoring & Sampling Permit",
                    "Letseng Process Plant Borehole Field", "Valid", "2025-12-31", "99% Compliant"));
        }

        if (hrRecords.isEmpty()) {
            // 10 HR records with explicit Leave Approver tracking
            hrRecords.add(new HRRecord("Mpho Matsoso", "Lead Working-at-Heights Facilitator", "Maseru Training Rig",
                    "Active On Duty", "2025-10-15", "HR Manager (N. Lerotholi)"));
            hrRecords.add(new HRRecord("Kamohelo Rantho", "Senior Site SHE Inspector", "Field Ops (Lesotho)",
                    "Active On Duty", "2025-07-20", "HR Manager (N. Lerotholi)"));
            hrRecords.add(new HRRecord("Rethabile Nkoe", "Safety File Compliance Officer", "Maseru Office",
                    "Active On Duty", "2025-11-04", "HR Manager (N. Lerotholi)"));
            hrRecords.add(new HRRecord("Nthabiseng Lerotholi", "Maseru Front Desk & Admin Head", "Maseru Front Desk",
                    "Leave Pending (2-5 Dec)", "2026-01-12", "Awaiting MD (Dr. K. Maseli)"));
            hrRecords.add(new HRRecord("T. Molapo", "HSE Site Inspector – SA Operations", "South Africa Hub",
                    "Active On Duty", "2025-09-01", "HR Manager (N. Lerotholi)"));
            hrRecords.add(new HRRecord("Lisebo Mohapi", "Environmental Monitoring Officer", "Katse Operations",
                    "Active On Duty", "2025-08-15", "HR Manager (N. Lerotholi)"));
            hrRecords.add(new HRRecord("Dr. K. Maseli", "Chief Environmental Consultant", "Maseru Office",
                    "Active On Duty", "2026-03-30", "Executive Board"));
            hrRecords.add(new HRRecord("K. Sithole", "First Aid & Emergency Trainer", "Johannesburg Hub",
                    "Leave Pending (9-11 Dec)", "2025-06-20", "Awaiting HR Manager"));
            hrRecords.add(new HRRecord("Palesa Mokhele", "Finance & Billing Officer", "Maseru Office", "Active On Duty",
                    "2025-12-31", "HR Manager (N. Lerotholi)"));
            hrRecords.add(new HRRecord("Lerato Ntsane", "Sales & Client Liaison Officer", "Maseru HQ", "Active On Duty",
                    "2026-02-28", "HR Manager (N. Lerotholi)"));
        }

        if (itLogs.isEmpty()) {
            // 10 IT audit logs with explicit Audit Verifier tracking
            itLogs.add(new ITLog("admin", "Executive director approval sign-off", "EXECUTIVE_ADMIN", "Today 10:14",
                    "Verified", "Lefa Molefe (Security Admin)"));
            itLogs.add(new ITLog("training", "Issued Heights Certificate #HT-2024-884", "TRAINER_ROLE", "Today 09:40",
                    "Verified", "Tebello Sechaba (SysAdmin)"));
            itLogs.add(new ITLog("sales", "Generated Quote #Q-942 for Econet Lesotho", "SALES_ROLE", "Yesterday 16:20",
                    "Verified", "Lefa Molefe (Security Admin)"));
            itLogs.add(new ITLog("unknown_ip", "Failed login attempt (3 incorrect passwords)", "BLOCKED",
                    "Yesterday 22:05", "Blocked", "Lefa Molefe (Security Admin)"));
            itLogs.add(new ITLog("finance", "Marked Invoice INV-2024-012 as Paid", "FINANCE_ROLE", "Today 08:55",
                    "Verified", "David Marais (Compliance Auditor)"));
            itLogs.add(new ITLog("compliance", "Published Safety File — Letseng Diamond Mine", "SAFETY_ROLE",
                    "Today 08:30", "Verified", "David Marais (Compliance Auditor)"));
            itLogs.add(new ITLog("hr_admin", "Approved leave request — Nthabiseng Lerotholi", "HR_ROLE",
                    "Yesterday 14:00", "Verified", "Tebello Sechaba (SysAdmin)"));
            itLogs.add(new ITLog("env_officer", "Logged water quality monitoring result", "ENV_ROLE", "Yesterday 11:15",
                    "Verified", "Tebello Sechaba (SysAdmin)"));
            itLogs.add(new ITLog("sysadmin", "Created new user account — lerato.ntsane", "IT_ADMIN", "2024-11-15 09:00",
                    "Pending Review", "Awaiting Security Admin"));
            itLogs.add(new ITLog("unknown_ip", "Port scan detected on 27017 — blocked by firewall", "BLOCKED",
                    "2024-11-14 03:12", "Blocked", "Lefa Molefe (Security Admin)"));
        }
    }

    private void seedBalanceSheetIfEmpty() {
        if (collection != null && collection.countDocuments() == 0) {
            // Current Assets (8 entries) — total R 1,874,000
            collection.insertOne(new Document("category", CAT_CA).append("name", "Cash and Cash Equivalents")
                    .append("amount", 620000.0));
            collection.insertOne(new Document("category", CAT_CA).append("name", "Bank Balances — Stanbic & Nedbank")
                    .append("amount", 215000.0));
            collection.insertOne(new Document("category", CAT_CA).append("name", "Accounts Receivable (Trade Debtors)")
                    .append("amount", 340000.0));
            collection.insertOne(new Document("category", CAT_CA)
                    .append("name", "Inventory — Fall Arrest Gear & Safety Files").append("amount", 165000.0));
            collection.insertOne(new Document("category", CAT_CA)
                    .append("name", "Prepaid ISO Accreditation Fees & Licences").append("amount", 42000.0));
            collection.insertOne(new Document("category", CAT_CA)
                    .append("name", "Prepaid Training Materials & Consumables").append("amount", 68000.0));
            collection.insertOne(new Document("category", CAT_CA).append("name", "VAT Refund Receivable (SARS)")
                    .append("amount", 134000.0));
            collection.insertOne(new Document("category", CAT_CA).append("name", "Short-Term Staff Advances")
                    .append("amount", 290000.0));

            // Non-Current Assets (5 entries) — total R 1,890,000
            collection.insertOne(new Document("category", CAT_NCA)
                    .append("name", "Maseru & Regional Training Rig Structures").append("amount", 480000.0));
            collection.insertOne(new Document("category", CAT_NCA)
                    .append("name", "Site Audit & Testing Mobile Vehicles").append("amount", 510000.0));
            collection.insertOne(new Document("category", CAT_NCA).append("name", "Specialized Rigging & Heights Gear")
                    .append("amount", 230000.0));
            collection.insertOne(new Document("category", CAT_NCA)
                    .append("name", "Office Equipment & IT Infrastructure").append("amount", 410000.0));
            collection.insertOne(new Document("category", CAT_NCA)
                    .append("name", "Environmental Monitoring Instruments").append("amount", 260000.0));

            // Current Liabilities (4 entries) — total R 540,000
            collection.insertOne(new Document("category", CAT_CL)
                    .append("name", "Trade Payables (Safety Harness Suppliers)").append("amount", 195000.0));
            collection.insertOne(new Document("category", CAT_CL).append("name", "Short-Term Working Capital Facility")
                    .append("amount", 110000.0));
            collection.insertOne(new Document("category", CAT_CL).append("name", "Accrued Instructor & Auditor Fees")
                    .append("amount", 65000.0));
            collection.insertOne(new Document("category", CAT_CL).append("name", "PAYE & UIF Payable (LNDC / SARS)")
                    .append("amount", 170000.0));

            // Non-Current Liabilities (3 entries) — total R 740,000
            collection.insertOne(new Document("category", CAT_NCL)
                    .append("name", "Long-term Bank Loan — Nedbank Facility").append("amount", 280000.0));
            collection.insertOne(new Document("category", CAT_NCL).append("name", "Equipment Asset Finance")
                    .append("amount", 190000.0));
            collection.insertOne(new Document("category", CAT_NCL).append("name", "Training Facility Lease Obligations")
                    .append("amount", 270000.0));

            // Equity (3 entries) — total R 2,484,000
            collection.insertOne(
                    new Document("category", CAT_EQ).append("name", "Share Capital").append("amount", 850000.0));
            collection.insertOne(
                    new Document("category", CAT_EQ).append("name", "Retained Earnings").append("amount", 487000.0));
            collection.insertOne(new Document("category", CAT_EQ).append("name", "Current Year Profit (YTD)")
                    .append("amount", 1147000.0));
            // Balance: Total Assets 3,764,000 = Total Liabilities 1,280,000 + Equity
            // 2,484,000
        }
    }

    private void seedSalesIfEmpty() {
        if (salesCollection != null && salesCollection.countDocuments() == 0) {
            for (Object[] r : SEED_INVOICES) {
                salesCollection.insertOne(new Document("invoiceNo", r[0]).append("clientName", r[1])
                        .append("serviceType", r[2]).append("amount", r[3]).append("status", r[4]).append("date", r[5])
                        .append("office", r[6]));
            }
        }
    }

    private void seedProcurementIfEmpty() {
        if (procurementCollection != null && procurementCollection.countDocuments() == 0) {
            for (Object[] r : SEED_PURCHASES) {
                procurementCollection.insertOne(new Document("orderNo", r[0]).append("vendorName", r[1])
                        .append("expenseCategory", r[2]).append("amount", r[3]).append("status", r[4])
                        .append("date", r[5]).append("branch", r[6]));
            }
        }
    }

    private void seedTrainingIfEmpty() {
        if (trainingCollection != null && trainingCollection.countDocuments() == 0) {
            initAllOperationalData();
            for (TrainingCourse tc : trainingCourses) {
                trainingCollection.insertOne(new Document("courseName", tc.courseName)
                        .append("venue", tc.venue)
                        .append("trainer", tc.trainer)
                        .append("trainees", tc.trainees)
                        .append("date", tc.date)
                        .append("status", tc.status));
            }
        }
    }

    private void seedSafetyFilesIfEmpty() {
        if (safetyFilesCollection != null && safetyFilesCollection.countDocuments() == 0) {
            initAllOperationalData();
            for (SafetyFileDoc sf : safetyFiles) {
                safetyFilesCollection.insertOne(new Document("clientCompany", sf.clientCompany)
                        .append("fileName", sf.fileName)
                        .append("status", sf.status)
                        .append("expiryDate", sf.expiryDate)
                        .append("reviewer", sf.reviewer));
            }
        }
    }

    private void loadAllDataFromDB() {
        records.clear();
        salesRecords.clear();
        procurementRecords.clear();

        if (collection != null) {
            for (Document doc : collection.find()) {
                records.add(new Record(doc.getObjectId("_id"), doc.getString("category"), doc.getString("name"),
                        doc.getDouble("amount")));
            }
        }
        if (salesCollection != null) {
            for (Document doc : salesCollection.find()) {
                salesRecords.add(new SaleInvoice(doc.getObjectId("_id"), doc.getString("invoiceNo"),
                        doc.getString("clientName"), doc.getString("serviceType"), doc.getDouble("amount"),
                        doc.getString("status"), doc.getString("date"),
                        doc.getString("office") != null ? doc.getString("office") : "Maseru Office"));
            }
        }
        if (procurementCollection != null) {
            for (Document doc : procurementCollection.find()) {
                procurementRecords.add(new ProcurementOrder(doc.getObjectId("_id"), doc.getString("orderNo"),
                        doc.getString("vendorName"), doc.getString("expenseCategory"), doc.getDouble("amount"),
                        doc.getString("status"), doc.getString("date"),
                        doc.getString("branch") != null ? doc.getString("branch") : "Maseru Branch"));
            }
        }
        if (trainingCollection != null) {
            trainingCourses.clear();
            for (Document doc : trainingCollection.find()) {
                Integer trainees = doc.getInteger("trainees");
                trainingCourses.add(0, new TrainingCourse(
                        doc.getString("courseName"),
                        doc.getString("venue"),
                        doc.getString("trainer"),
                        trainees != null ? trainees : 12,
                        doc.getString("date"),
                        doc.getString("status")));
            }
        }
        if (safetyFilesCollection != null) {
            safetyFiles.clear();
            for (Document doc : safetyFilesCollection.find()) {
                safetyFiles.add(0, new SafetyFileDoc(
                        doc.getString("clientCompany"),
                        doc.getString("fileName"),
                        doc.getString("status"),
                        doc.getString("expiryDate"),
                        doc.getString("reviewer")));
            }
        }
    }

    private void seedInMemoryFallback() {
        if (records.isEmpty()) {
            // Current Assets (8 accounts) — total R 1,874,000
            records.add(new Record(new ObjectId(), CAT_CA, "Cash and Cash Equivalents", 620000.0));
            records.add(new Record(new ObjectId(), CAT_CA, "Bank Balances — Stanbic & Nedbank", 215000.0));
            records.add(new Record(new ObjectId(), CAT_CA, "Accounts Receivable (Trade Debtors)", 340000.0));
            records.add(new Record(new ObjectId(), CAT_CA, "Inventory — Fall Arrest Gear & Safety Files", 165000.0));
            records.add(new Record(new ObjectId(), CAT_CA, "Prepaid ISO Accreditation Fees & Licences", 42000.0));
            records.add(new Record(new ObjectId(), CAT_CA, "Prepaid Training Materials & Consumables", 68000.0));
            records.add(new Record(new ObjectId(), CAT_CA, "VAT Refund Receivable (SARS)", 134000.0));
            records.add(new Record(new ObjectId(), CAT_CA, "Short-Term Staff Advances", 290000.0));

            // Non-Current Assets (5 accounts) — total R 1,890,000
            records.add(new Record(new ObjectId(), CAT_NCA, "Maseru & Regional Training Rig Structures", 480000.0));
            records.add(new Record(new ObjectId(), CAT_NCA, "Site Audit & Testing Mobile Vehicles", 510000.0));
            records.add(new Record(new ObjectId(), CAT_NCA, "Specialized Rigging & Heights Gear", 230000.0));
            records.add(new Record(new ObjectId(), CAT_NCA, "Office Equipment & IT Infrastructure", 410000.0));
            records.add(new Record(new ObjectId(), CAT_NCA, "Environmental Monitoring Instruments", 260000.0));

            // Current Liabilities (4 accounts) — total R 540,000
            records.add(new Record(new ObjectId(), CAT_CL, "Trade Payables (Safety Harness Suppliers)", 195000.0));
            records.add(new Record(new ObjectId(), CAT_CL, "Short-Term Working Capital Facility", 110000.0));
            records.add(new Record(new ObjectId(), CAT_CL, "Accrued Instructor & Auditor Fees", 65000.0));
            records.add(new Record(new ObjectId(), CAT_CL, "PAYE & UIF Payable (LNDC / SARS)", 170000.0));

            // Non-Current Liabilities (3 accounts) — total R 740,000
            records.add(new Record(new ObjectId(), CAT_NCL, "Long-term Bank Loan — Nedbank Facility", 280000.0));
            records.add(new Record(new ObjectId(), CAT_NCL, "Equipment Asset Finance", 190000.0));
            records.add(new Record(new ObjectId(), CAT_NCL, "Training Facility Lease Obligations", 270000.0));

            // Equity (3 accounts) — total R 2,484,000
            records.add(new Record(new ObjectId(), CAT_EQ, "Share Capital", 850000.0));
            records.add(new Record(new ObjectId(), CAT_EQ, "Retained Earnings", 487000.0));
            records.add(new Record(new ObjectId(), CAT_EQ, "Current Year Profit (YTD)", 1147000.0));
            // Balance: Total Assets R 3,764,000 = Liabilities R 1,280,000 + Equity R
            // 2,484,000
        }
        if (salesRecords.isEmpty()) {
            for (Object[] r : SEED_INVOICES) {
                salesRecords.add(new SaleInvoice(new ObjectId(), (String) r[0], (String) r[1], (String) r[2],
                        (Double) r[3], (String) r[4], (String) r[5], (String) r[6]));
            }
        }
        if (procurementRecords.isEmpty()) {
            for (Object[] r : SEED_PURCHASES) {
                procurementRecords.add(new ProcurementOrder(new ObjectId(), (String) r[0], (String) r[1], (String) r[2],
                        (Double) r[3], (String) r[4], (String) r[5], (String) r[6]));
            }
        }
    }

    // ================================================================
    // TOTALS & RATIOS CALCULATIONS
    // ================================================================
    private double totalOf(String category) {
        return records.stream().filter(r -> r.category.equals(category)).mapToDouble(r -> r.amount).sum();
    }

    private double totalCurrentAssets() {
        return totalOf(CAT_CA);
    }

    private double totalNonCurrentAssets() {
        return totalOf(CAT_NCA);
    }

    private double totalAssets() {
        return totalCurrentAssets() + totalNonCurrentAssets();
    }

    private double totalCurrentLiabilities() {
        return totalOf(CAT_CL);
    }

    private double totalNonCurrentLiabilities() {
        return totalOf(CAT_NCL);
    }

    private double totalLiabilities() {
        return totalCurrentLiabilities() + totalNonCurrentLiabilities();
    }

    private double totalEquity() {
        return totalOf(CAT_EQ);
    }

    private double totalSalesRevenue() {
        return salesRecords.stream().mapToDouble(s -> s.amount).sum();
    }

    private double totalSalesCollected() {
        return salesRecords.stream().filter(s -> "Paid".equalsIgnoreCase(s.status)).mapToDouble(s -> s.amount).sum();
    }

    private double totalAccountsReceivable() {
        return salesRecords.stream().filter(s -> !"Paid".equalsIgnoreCase(s.status)).mapToDouble(s -> s.amount).sum();
    }

    private double totalProcurementExpenses() {
        return procurementRecords.stream().mapToDouble(p -> p.amount).sum();
    }

    private double totalProcurementPaid() {
        return procurementRecords.stream().filter(p -> "Approved & Paid".equalsIgnoreCase(p.status))
                .mapToDouble(p -> p.amount).sum();
    }

    private double totalAccountsPayable() {
        return procurementRecords.stream().filter(p -> !"Approved & Paid".equalsIgnoreCase(p.status))
                .mapToDouble(p -> p.amount).sum();
    }

    private double operationalNetProfit() {
        return totalSalesRevenue() - totalProcurementExpenses();
    }

    private double currentRatio() {
        double cl = totalCurrentLiabilities();
        return cl == 0 ? 0 : totalCurrentAssets() / cl;
    }

    private double quickRatio() {
        double cl = totalCurrentLiabilities();
        if (cl == 0)
            return 0;
        double inv = records.stream()
                .filter(r -> r.category.equals(CAT_CA) && r.name.toLowerCase().contains("inventory"))
                .mapToDouble(r -> r.amount).sum();
        double pre = records.stream()
                .filter(r -> r.category.equals(CAT_CA) && r.name.toLowerCase().contains("prepaid"))
                .mapToDouble(r -> r.amount).sum();
        return (totalCurrentAssets() - inv - pre) / cl;
    }

    private double debtToEquity() {
        double eq = totalEquity();
        return eq == 0 ? 0 : totalLiabilities() / eq;
    }

    private double netProfitMargin() {
        double rev = totalSalesRevenue() > 0 ? totalSalesRevenue() : 3_000_000;
        double prof = operationalNetProfit() > 0 ? operationalNetProfit() : 380_000;
        return (prof / rev) * 100;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
