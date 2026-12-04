package com.dess.dashboard;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.bson.Document;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class DESSWebServer {

    private static MongoCollection<Document> balanceSheetCol;
    private static MongoCollection<Document> salesCol;
    private static MongoCollection<Document> procureCol;

    private static final List<Map<String, Object>> fallbackBalance = new ArrayList<>();
    private static final Map<String, String[]> CREDENTIALS = new LinkedHashMap<>();

    static {
        CREDENTIALS.put("md", new String[]{"md123", "Dr. K. Maseli", "Managing Director", "Executive / Management"});
        CREDENTIALS.put("ops.dir", new String[]{"ops123", "Themba Ndlovu", "Operations Director", "Executive / Management"});
        CREDENTIALS.put("reg.mgr", new String[]{"reg123", "Lineo Motsoene", "Regional Manager (SA & Maseru)", "Executive / Management"});
        CREDENTIALS.put("train.mgr", new String[]{"train123", "Mpho Matsoso", "Training Manager", "Training Dept"});
        CREDENTIALS.put("assessor", new String[]{"train123", "K. Sithole", "Facilitator / Assessor", "Training Dept"});
        CREDENTIALS.put("train.coord", new String[]{"train123", "Masechaba Raleie", "Training Coordinator (Maseru / SA)", "Training Dept"});
        CREDENTIALS.put("comp.mgr", new String[]{"safety123", "Rethabile Nkoe", "Compliance Manager", "Safety Files & Compliance"});
        CREDENTIALS.put("safety.off", new String[]{"safety123", "Puleng Moloi", "Safety File Officer", "Safety Files & Compliance"});
        CREDENTIALS.put("doc.ctrl", new String[]{"safety123", "Tsepiso Khama", "Document Controller", "Safety Files & Compliance"});
        CREDENTIALS.put("comp.auditor", new String[]{"safety123", "David Marais", "Compliance Auditor", "Safety Files & Compliance"});
        CREDENTIALS.put("hse.mgr", new String[]{"site123", "Kamohelo Rantho", "HSE Operations Manager", "Site Operations (HSE)"});
        CREDENTIALS.put("she.officer", new String[]{"site123", "Palesa Khoza", "SHE Officer / Site Inspector", "Site Operations (HSE)"});
        CREDENTIALS.put("env.mgr", new String[]{"env123", "Dr. K. Maseli", "Environmental Manager", "Environmental Services"});
        CREDENTIALS.put("env.off", new String[]{"env123", "Lisebo Mohapi", "Environmental Officer", "Environmental Services"});
        CREDENTIALS.put("sales.mgr", new String[]{"sales123", "Thabo Molapo", "Sales Manager", "Sales & Client Services"});
        CREDENTIALS.put("acc.exec", new String[]{"sales123", "Lerato Ntsane", "Account Executive", "Sales & Client Services"});
        CREDENTIALS.put("client.succ", new String[]{"sales123", "Ntseliseng Hlaele", "Client Success Officer", "Sales & Client Services"});
        CREDENTIALS.put("fin.mgr", new String[]{"finance123", "Mpho Radebe", "Finance Manager", "Finance Department"});
        CREDENTIALS.put("acc.clerk", new String[]{"finance123", "Palesa Mokhele", "Accounts Clerk", "Finance Department"});
        CREDENTIALS.put("debtors.off", new String[]{"finance123", "Sipho Khumalo", "Debtors Officer", "Finance Department"});
        CREDENTIALS.put("hr.mgr", new String[]{"hr123", "Nthabiseng Lerotholi", "HR Manager", "HR & Maseru Admin"});
        CREDENTIALS.put("hr.off", new String[]{"hr123", "Mamello Nkuebe", "HR Officer", "HR & Maseru Admin"});
        CREDENTIALS.put("admin.maseru", new String[]{"hr123", "Boitumelo Moeti", "Maseru Office Administrator / Reception", "HR & Maseru Admin"});
        CREDENTIALS.put("sysadmin", new String[]{"it123", "Tebello Sechaba", "System Administrator", "IT & System Admin"});
        CREDENTIALS.put("sec.admin", new String[]{"it123", "Lefa Molefe", "Security Administrator", "IT & System Admin"});
        CREDENTIALS.put("client", new String[]{"client123", "J. Van Der Merwe", "Client Admin (External Portal)", "External Portals"});

        addFallback("Current Assets", "Cash and Cash Equivalents", 620000);
        addFallback("Current Assets", "Bank Balances - Stanbic & Nedbank", 215000);
        addFallback("Current Assets", "Accounts Receivable (Trade Debtors)", 340000);
        addFallback("Current Assets", "Inventory - Fall Arrest Gear & Safety Files", 165000);
        addFallback("Non-Current Assets", "Maseru & Regional Training Rig Structures", 480000);
        addFallback("Non-Current Assets", "Site Audit & Testing Mobile Vehicles", 510000);
        addFallback("Non-Current Assets", "Office Equipment & IT Infrastructure", 410000);
        addFallback("Current Liabilities", "Trade Payables (Safety Harness Suppliers)", 195000);
        addFallback("Current Liabilities", "PAYE & UIF Payable (LNDC / SARS)", 170000);
        addFallback("Non-Current Liabilities", "Long-term Bank Loan - Nedbank Facility", 280000);
        addFallback("Equity", "Share Capital", 850000);
        addFallback("Equity", "Retained Earnings", 487000);
        addFallback("Equity", "Current Year Profit (YTD)", 1147000);
    }

    private static void addFallback(String cat, String name, double amt) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("category", cat);
        m.put("name", name);
        m.put("amount", amt);
        fallbackBalance.add(m);
    }

    public static void main(String[] args) throws Exception {
        String mongoUri = System.getenv("MONGODB_URI");
        if (mongoUri == null || mongoUri.isBlank()) {
            mongoUri = "mongodb://localhost:27017/?serverSelectionTimeoutMS=1500";
        }
        try {
            MongoClient client = MongoClients.create(mongoUri);
            MongoDatabase db = client.getDatabase("DESS_Dashboard");
            db.runCommand(new Document("ping", 1));
            balanceSheetCol = db.getCollection("balance_sheet");
            salesCol = db.getCollection("sales_invoices");
            procureCol = db.getCollection("procurement_expenses");
            System.out.println("Connected to MongoDB DESS_Dashboard");
        } catch (Exception e) {
            System.out.println("MongoDB unavailable, running with in-memory data: " + e.getMessage());
        }

        int port = 8080;
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            port = Integer.parseInt(envPort.trim());
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", DESSWebServer::handleIndex);
        server.createContext("/api/login", DESSWebServer::handleLogin);
        server.createContext("/api/data", DESSWebServer::handleData);
        server.createContext("/api/balance-sheet", DESSWebServer::handleAddBalance);
        server.createContext("/api/balance-sheet/delete", DESSWebServer::handleDeleteBalance);
        server.setExecutor(null);
        server.start();
        System.out.println("DESSWebServer listening on port " + port);
    }

    private static void handleIndex(HttpExchange ex) throws IOException {
        byte[] bytes = HTML_PAGE.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void handleLogin(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"ok\":false}");
            return;
        }
        String body = readBody(ex);
        String user = extractJson(body, "username");
        String pass = extractJson(body, "password");
        String[] info = CREDENTIALS.get(user.toLowerCase());
        if (info == null || !info[0].equals(pass)) {
            sendJson(ex, 401, "{\"ok\":false,\"error\":\"Invalid username or security password. Access denied.\"}");
            return;
        }
        String json = String.format("{\"ok\":true,\"fullName\":\"%s\",\"role\":\"%s\",\"dept\":\"%s\"}",
                esc(info[1]), esc(info[2]), esc(info[3]));
        sendJson(ex, 200, json);
    }

    private static void handleData(HttpExchange ex) throws IOException {
        double ca = 0, nca = 0, cl = 0, ncl = 0, eq = 0;
        StringBuilder rows = new StringBuilder("[");
        List<Document> docs = new ArrayList<>();
        if (balanceSheetCol != null) {
            for (Document d : balanceSheetCol.find()) docs.add(d);
        } else {
            for (Map<String, Object> m : fallbackBalance) {
                docs.add(new Document("category", m.get("category")).append("name", m.get("name")).append("amount", m.get("amount")));
            }
        }
        for (int i = 0; i < docs.size(); i++) {
            Document d = docs.get(i);
            String cat = d.getString("category");
            String name = d.getString("name");
            double amt = d.getDouble("amount") != null ? d.getDouble("amount") : 0;
            if ("Current Assets".equals(cat)) ca += amt;
            else if ("Non-Current Assets".equals(cat)) nca += amt;
            else if ("Current Liabilities".equals(cat)) cl += amt;
            else if ("Non-Current Liabilities".equals(cat)) ncl += amt;
            else if ("Equity".equals(cat)) eq += amt;
            if (i > 0) rows.append(",");
            rows.append(String.format("{\"category\":\"%s\",\"name\":\"%s\",\"amount\":%.2f}", esc(cat), esc(name), amt));
        }
        rows.append("]");

        double rev = 1243000, col = 890000, cost = 251000;
        if (salesCol != null && salesCol.countDocuments() > 0) {
            rev = 0; col = 0;
            for (Document s : salesCol.find()) {
                double a = s.getDouble("amount") != null ? s.getDouble("amount") : 0;
                rev += a;
                if ("Paid".equalsIgnoreCase(s.getString("status"))) col += a;
            }
        }
        if (procureCol != null && procureCol.countDocuments() > 0) {
            cost = 0;
            for (Document p : procureCol.find()) {
                cost += p.getDouble("amount") != null ? p.getDouble("amount") : 0;
            }
        }
        String json = String.format(Locale.US,
                "{\"ca\":%.2f,\"nca\":%.2f,\"cl\":%.2f,\"ncl\":%.2f,\"eq\":%.2f,\"rev\":%.2f,\"col\":%.2f,\"cost\":%.2f,\"margin\":%.2f,\"accounts\":%s}",
                ca, nca, cl, ncl, eq, rev, col, cost, (rev - cost), rows.toString());
        sendJson(ex, 200, json);
    }

    private static void handleAddBalance(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"ok\":false}");
            return;
        }
        String body = readBody(ex);
        String cat = extractJson(body, "category");
        String name = extractJson(body, "name");
        double amt = Double.parseDouble(extractJson(body, "amount"));
        if (balanceSheetCol != null) {
            balanceSheetCol.insertOne(new Document("category", cat).append("name", name).append("amount", amt));
        } else {
            addFallback(cat, name, amt);
        }
        sendJson(ex, 200, "{\"ok\":true}");
    }

    private static void handleDeleteBalance(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"ok\":false}");
            return;
        }
        String body = readBody(ex);
        String name = extractJson(body, "name");
        if (balanceSheetCol != null) {
            balanceSheetCol.deleteOne(new Document("name", name));
        } else {
            fallbackBalance.removeIf(m -> name.equals(m.get("name")));
        }
        sendJson(ex, 200, "{\"ok\":true}");
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void sendJson(HttpExchange ex, int code, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String extractJson(String json, String key) {
        String pat = "\"" + key + "\":";
        int idx = json.indexOf(pat);
        if (idx < 0) return "";
        int start = idx + pat.length();
        while (start < json.length() && (json.charAt(start) == ' ' || json.charAt(start) == '"')) start++;
        int end = start;
        boolean quoted = json.charAt(start - 1) == '"';
        while (end < json.length() && (quoted ? json.charAt(end) != '"' : (json.charAt(end) != ',' && json.charAt(end) != '}'))) {
            end++;
        }
        return json.substring(start, end).trim();
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static final String HTML_PAGE = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>DESS Group — Daily Environmental Safety Solutions (FIS &amp; Operations)</title>
<script src="https://cdn.jsdelivr.net/npm/chart.js"></script>
<style>
  *{box-sizing:border-box}
  body{margin:0;font-family:'Segoe UI',system-ui,sans-serif;background:#F4F8FF;color:#0A1F44}
  .login-wrap{min-height:100vh;display:flex;align-items:center;justify-content:center;padding:20px}
  .login-card{display:flex;max-width:860px;width:100%;min-height:520px;background:#fff;border-radius:24px;box-shadow:0 20px 50px rgba(11,79,214,.12);overflow:hidden;border:1.5px solid #DCE5F5}
  .brand{width:350px;background:linear-gradient(135deg,#0B4FD6 0%,#062B7A 100%);color:#fff;padding:42px 34px;display:flex;flex-direction:column;justify-content:space-between}
  .logo-row{display:flex;align-items:center;gap:12px}
  .d-mark{width:44px;height:44px;border-radius:12px;background:#fff;color:#0B4FD6;font-size:22px;font-weight:800;display:flex;align-items:center;justify-content:center;position:relative}
  .d-dot{width:12px;height:12px;border-radius:50%;background:#FF7A1A;border:2.5px solid #0B4FD6;position:absolute;bottom:-3px;right:-3px}
  .form-pane{flex:1;padding:38px 44px;display:flex;flex-direction:column;justify-content:center}
  label{display:block;font-size:10.5px;font-weight:700;color:#5B6B8C;margin:12px 0 4px;letter-spacing:.5px}
  input,select{width:100%;padding:10px 12px;border:1px solid #DCE5F5;border-radius:10px;font-size:13px;background:#fff;color:#0A1F44}
  .btn-orange{width:100%;margin-top:18px;padding:12px;border:none;border-radius:10px;background:linear-gradient(90deg,#FF7A1A,#E5640A);color:#fff;font-weight:700;font-size:14px;cursor:pointer}
  .err{color:#C73232;font-size:12px;font-weight:700;margin-top:8px}
  .shell{display:none;min-height:100vh;flex-direction:column}
  .topbar{background:#fff;padding:12px 24px;border-bottom:1px solid #DCE5F5;display:flex;justify-content:space-between;align-items:center;box-shadow:0 4px 10px rgba(11,79,214,.05)}
  .body-wrap{display:flex;flex:1;min-height:calc(100vh - 61px)}
  .sidebar{width:265px;background:linear-gradient(180deg,#0B4FD6 0%,#062B7A 100%);padding:16px 12px;display:flex;flex-direction:column;color:#fff;flex-shrink:0}
  .who-card{background:rgba(255,255,255,.12);border-radius:12px;padding:10px;margin-bottom:10px}
  .branch-pill{display:inline-block;background:#FF7A1A;color:#fff;border-radius:99px;padding:2px 8px;font-size:9.5px;font-weight:700;margin-top:4px}
  .sec-lbl{color:rgba(255,255,255,.6);font-size:9.5px;font-weight:700;padding:8px 6px 4px;letter-spacing:.5px}
  .nav-btn{width:100%;text-align:left;background:transparent;border:none;color:rgba(255,255,255,.88);padding:7px 10px;border-radius:8px;font-size:12px;cursor:pointer;margin-bottom:2px}
  .nav-btn:hover{background:rgba(255,255,255,.12)}
  .nav-btn.active{background:#fff;color:#0B4FD6;font-weight:700}
  .content{flex:1;padding:18px 22px;overflow-y:auto}
  .banner{background:#fff;border:1px solid #DCE5F5;border-radius:14px;padding:14px 18px;margin-bottom:16px;box-shadow:0 4px 12px rgba(11,79,214,.04)}
  .role-pill{display:inline-block;background:#FF7A1A;color:#fff;border-radius:99px;padding:2px 10px;font-size:11px;font-weight:700;margin-left:8px}
  .kpis{display:grid;grid-template-columns:repeat(4,1fr);gap:14px;margin-bottom:16px}
  .kpi{background:#fff;border:1px solid #DCE5F5;border-radius:14px;padding:14px 16px;box-shadow:0 4px 12px rgba(11,79,214,.04)}
  .charts{display:grid;grid-template-columns:1.35fr 1fr;gap:16px;margin-bottom:16px}
  .card{background:#fff;border:1px solid #DCE5F5;border-radius:16px;padding:16px;box-shadow:0 4px 15px rgba(11,79,214,.05)}
  table{width:100%;border-collapse:collapse;font-size:12.5px}
  th,td{padding:9px 10px;border-bottom:1px solid #EDF2F7;text-align:left}
  th{color:#5B6B8C;font-size:10.5px;text-transform:uppercase}
  .badge-b{background:#E6EEFF;color:#0B4FD6;padding:3px 9px;border-radius:99px;font-size:11px;font-weight:700}
  .badge-o{background:#FFF0E3;color:#E5640A;padding:3px 9px;border-radius:99px;font-size:11px;font-weight:700}
  @media(max-width:900px){.login-card,.body-wrap{flex-direction:column}.brand,.sidebar{width:100%}.kpis,.charts{grid-template-columns:1fr}}
</style>
</head>
<body>
<div id="loginView" class="login-wrap">
  <div class="login-card">
    <div class="brand">
      <div class="logo-row"><div class="d-mark">D<div class="d-dot"></div></div><div><div style="font-size:20px;font-weight:700">DESS Group</div><div style="font-size:11px;opacity:.8">Daily Environmental Safety Solutions</div></div></div>
      <div><div style="font-size:30px;font-weight:700">Safe sites.</div><div style="font-size:30px;font-weight:700;color:#FFB070;font-style:italic">Certified people.</div><p style="font-size:12.5px;opacity:.85;line-height:1.4">Accredited Working-at-Heights &amp; Environmental Site Safety Solutions.</p></div>
      <div style="font-size:11.5px;opacity:.85">✓ Accredited HSE &nbsp;|&nbsp; 🇿🇦 SA &nbsp;|&nbsp; 🇱🇸 Maseru</div>
    </div>
    <div class="form-pane">
      <h2 style="margin:0 0 4px">Account Sign In</h2>
      <p style="margin:0 0 10px;color:#5B6B8C;font-size:12.5px">Please enter your department credentials to access the workspace.</p>
      <label>ASSIGNED ROLE</label>
      <select id="roleSel" onchange="syncCreds()">
        <option value="md|md123">1. Managing Director — Executive / Management</option>
        <option value="ops.dir|ops123">2. Operations Director — Executive / Management</option>
        <option value="reg.mgr|reg123">3. Regional Manager (SA &amp; Maseru) — Executive / Management</option>
        <option value="train.mgr|train123">4. Training Manager — Training Dept</option>
        <option value="assessor|train123">5. Facilitator / Assessor — Training Dept</option>
        <option value="train.coord|train123">6. Training Coordinator (Maseru / SA) — Training Dept</option>
        <option value="comp.mgr|safety123">7. Compliance Manager — Safety Files &amp; Compliance</option>
        <option value="safety.off|safety123">8. Safety File Officer — Safety Files &amp; Compliance</option>
        <option value="doc.ctrl|safety123">9. Document Controller — Safety Files &amp; Compliance</option>
        <option value="comp.auditor|safety123">10. Compliance Auditor — Safety Files &amp; Compliance</option>
        <option value="hse.mgr|site123">11. HSE Operations Manager — Site Operations (HSE)</option>
        <option value="she.officer|site123">12. SHE Officer / Site Inspector — Site Operations (HSE)</option>
        <option value="env.mgr|env123">13. Environmental Manager — Environmental Services</option>
        <option value="env.off|env123">14. Environmental Officer — Environmental Services</option>
        <option value="sales.mgr|sales123">15. Sales Manager — Sales &amp; Client Services</option>
        <option value="acc.exec|sales123">16. Account Executive — Sales &amp; Client Services</option>
        <option value="client.succ|sales123">17. Client Success Officer — Sales &amp; Client Services</option>
        <option value="fin.mgr|finance123">18. Finance Manager — Finance Department</option>
        <option value="acc.clerk|finance123">19. Accounts Clerk — Finance Department</option>
        <option value="debtors.off|finance123">20. Debtors Officer — Finance Department</option>
        <option value="hr.mgr|hr123">21. HR Manager — HR &amp; Maseru Admin</option>
        <option value="hr.off|hr123">22. HR Officer — HR &amp; Maseru Admin</option>
        <option value="admin.maseru|hr123">23. Maseru Office Administrator / Reception — HR &amp; Maseru Admin</option>
        <option value="sysadmin|it123">24. System Administrator — IT &amp; System Admin</option>
        <option value="sec.admin|it123">25. Security Administrator — IT &amp; System Admin</option>
        <option value="client|client123">26. Client Admin (External Portal) — External Portals</option>
      </select>
      <label>LOGIN USERNAME</label><input id="u" value="md">
      <label>OFFICE / BRANCH</label><select id="brSel"><option>Both Branches (Consolidated)</option><option>Maseru Regional Office (Sea-Point)</option><option>South Africa Operations Hub</option></select>
      <label>SECURITY PASSWORD</label><input id="p" type="password" value="md123">
      <button class="btn-orange" onclick="doLogin()">Sign In to Portal →</button>
      <div id="err" class="err"></div>
    </div>
  </div>
</div>

<div id="appView" class="shell">
  <div class="topbar">
    <div style="display:flex;align-items:center;gap:12px">
      <div class="d-mark" style="width:36px;height:36px;font-size:18px;background:#0B4FD6;color:#fff">D<div class="d-dot" style="width:10px;height:10px"></div></div>
      <div><div style="font-size:13.5px;font-weight:700">DESS GROUP &nbsp;•&nbsp; Daily Environmental Safety Solutions</div><div style="font-size:11px;color:#5B6B8C">Accredited Working-at-Heights &amp; Safety Compliance &nbsp;|&nbsp; Maseru, Lesotho &amp; South Africa</div></div>
    </div>
    <div style="display:flex;align-items:center;gap:10px">
      <div style="background:#E6EEFF;padding:5px 14px;border-radius:20px;text-align:right"><div id="topName" style="color:#0B4FD6;font-size:12px;font-weight:700"></div><div id="topRole" style="color:#5B6B8C;font-size:10px"></div></div>
      <button onclick="location.reload()" style="padding:7px 14px;border-radius:10px;border:1px solid #DCE5F5;background:#fff;font-weight:700;cursor:pointer">Sign Out</button>
    </div>
  </div>
  <div class="body-wrap">
    <div class="sidebar">
      <div class="who-card"><div id="sideName" style="font-size:12.5px;font-weight:700"></div><div id="sideDept" style="font-size:10.5px;opacity:.85"></div><div id="sideBr" class="branch-pill"></div></div>
      <div class="sec-lbl">AUTHORISED DEPARTMENTS</div>
      <div id="deptNav"></div>
      <div class="sec-lbl">FINANCIAL INTELLIGENCE (FIS)</div>
      <button class="nav-btn" onclick="showTab('ledger',this)">📋 &nbsp;Balance Sheet Ledger</button>
      <button class="nav-btn" onclick="showTab('ratios',this)">📈 &nbsp;Plain-English Ratios</button>
      <button class="nav-btn" onclick="showTab('trends',this)">📉 &nbsp;Forecasting &amp; Trends</button>
      <div style="flex:1"></div>
      <button class="btn-orange" style="margin-top:10px;padding:9px" onclick="location.reload()">🔄 Switch Department</button>
    </div>
    <div id="mainContent" class="content"></div>
  </div>
</div>

<script>
const fmt=n=>'R '+Math.round(n).toLocaleString('en-US');
let user={}, data={};
const DEPTS=[
  ['exec','🏛️ 1. Executive / Mgmt'],['train','🧗 2. Training Dept'],['files','📁 3. Safety Files & Compliance'],
  ['site','🦺 4. Site Operations (HSE)'],['env','🌿 5. Environmental Services'],['sales','💼 6. Sales & Client Services'],
  ['fin','💰 7. Finance Department'],['hr','👥 8. HR & Maseru Admin'],['it','🔒 9. IT & System Admin'],['client','🌐 10. External Portals']
];
function syncCreds(){const [u,p]=roleSel.value.split('|');document.getElementById('u').value=u;document.getElementById('p').value=p;}
async function doLogin(){
  const res=await fetch('/api/login',{method:'POST',body:JSON.stringify({username:u.value,password:p.value})});
  const d=await res.json();
  if(!d.ok){err.textContent='❌ '+d.error;return;}
  user={...d,branch:brSel.value};
  topName.textContent=d.fullName; topRole.textContent=d.role+' ('+user.branch+')';
  sideName.textContent=d.fullName; sideDept.textContent=d.dept; sideBr.textContent=user.branch;
  deptNav.innerHTML=DEPTS.map((x,i)=>`<button class="nav-btn ${i===0?'active':''}" onclick="showTab('${x[0]}',this)">${x[1]}</button>`).join('');
  loginView.style.display='none'; appView.style.display='flex';
  data=await (await fetch('/api/data')).json();
  showTab('exec',deptNav.children[0]);
}
function showTab(tab,btn){
  document.querySelectorAll('.nav-btn').forEach(b=>b.classList.remove('active'));
  if(btn)btn.classList.add('active');
  if(tab==='exec'){
    mainContent.innerHTML=`
      <div class="banner"><div style="font-size:15px;font-weight:700">🏛️ DEPT 1: EXECUTIVE / MANAGEMENT <span class="role-pill">Active Role: ${user.role}</span></div><div style="font-size:12px;color:#5B6B8C;margin-top:4px">Set direction, oversee South Africa and Maseru branches, review performance, and approve key decisions.</div></div>
      <div class="kpis">
        <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">TOTAL REVENUE (R)</div><h2 style="color:#0B4FD6;margin:6px 0">${fmt(data.rev)}</h2><span class="badge-b">Live Invoices</span></div>
        <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">NET MARGIN</div><h2 style="color:#FF7A1A;margin:6px 0">${fmt(data.margin)}</h2><span class="badge-o">Operating Profit</span></div>
        <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">TOTAL ASSETS</div><h2 style="color:#3D7BFF;margin:6px 0">${fmt(data.ca+data.nca)}</h2><span class="badge-b">Consolidated</span></div>
        <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">SHAREHOLDER EQUITY</div><h2 style="color:#16A085;margin:6px 0">${fmt(data.eq)}</h2><span class="badge-b">Retained Capital</span></div>
      </div>
      <div class="charts">
        <div class="card"><h4 style="margin:0 0 10px">CONSOLIDATED REVENUE, COLLECTIONS &amp; MARGIN (ZAR)</h4><canvas id="barC"></canvas></div>
        <div class="card"><h4 style="margin:0 0 10px">CONSOLIDATED CAPITAL ALLOCATION</h4><canvas id="pieC"></canvas></div>
      </div>`;
    new Chart(barC,{type:'bar',data:{labels:['HSE Billed','Collected','Gear Costs','Net Margin'],datasets:[{data:[data.rev,data.col,data.cost,data.margin],backgroundColor:['#0B4FD6','#16A085','#E05D00','#FF7A1A'],borderRadius:8}]},options:{plugins:{legend:{display:false}}}});
    new Chart(pieC,{type:'pie',data:{labels:['Liquid Receivables','Rigs & Equipment','Supplier Liabilities','Retained Equity'],datasets:[{data:[data.ca,data.nca,data.cl,data.eq],backgroundColor:['#0B4FD6','#3D7BFF','#FF7A1A','#6366F1']}]}});
  } else if(tab==='ledger'){
    mainContent.innerHTML=`
      <div class="banner"><div style="font-size:15px;font-weight:700">📋 GENERAL LEDGER — BALANCE SHEET ACCOUNTS</div><div style="font-size:12px;color:#5B6B8C;margin-top:4px">Live Balance Sheet accounts in South African Rand (ZAR)</div></div>
      <div class="card">
        <div style="display:flex;gap:8px;margin-bottom:12px;flex-wrap:wrap">
          <select id="bCat" style="width:190px"><option>Current Assets</option><option>Non-Current Assets</option><option>Current Liabilities</option><option>Non-Current Liabilities</option><option>Equity</option></select>
          <input id="bName" placeholder="Account Name" style="width:240px">
          <input id="bAmt" placeholder="Amount (R)" type="number" style="width:140px">
          <button onclick="addAcc()" style="padding:8px 16px;border:none;border-radius:8px;background:#0B4FD6;color:#fff;font-weight:700;cursor:pointer">Save Account</button>
        </div>
        <table><thead><tr><th>Category</th><th>Account Name</th><th>Amount (ZAR)</th><th>Action</th></tr></thead><tbody>${data.accounts.map(a=>`<tr><td><span class="badge-b">${a.category}</span></td><td><b>${a.name}</b></td><td>${fmt(a.amount)}</td><td><button onclick="delAcc('${a.name.replace(/'/g,"\\'")}')" style="padding:4px 10px;border:none;border-radius:6px;background:#FFF0E3;color:#C73232;font-weight:700;cursor:pointer">Delete</button></td></tr>`).join('')}</tbody></table>
      </div>`;
  } else if(tab==='ratios'){
    const cr=(data.cl?data.ca/data.cl:0).toFixed(2), de=(data.eq?(data.cl+data.ncl)/data.eq:0).toFixed(2), npm=(data.rev?(data.margin/data.rev)*100:0).toFixed(1);
    mainContent.innerHTML=`
      <div class="banner"><div style="font-size:15px;font-weight:700">📈 PLAIN-ENGLISH FINANCIAL RATIOS</div><div style="font-size:12px;color:#5B6B8C;margin-top:4px">Real-time liquidity, leverage, and profitability indicators</div></div>
      <div class="kpis">
        <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">CURRENT RATIO</div><h2 style="color:#0B4FD6;margin:6px 0">${cr}x</h2><span class="badge-b">Healthy Liquidity</span></div>
        <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">DEBT-TO-EQUITY</div><h2 style="color:#FF7A1A;margin:6px 0">${de}x</h2><span class="badge-o">Balanced Leverage</span></div>
        <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">NET PROFIT MARGIN</div><h2 style="color:#16A085;margin:6px 0">${npm}%</h2><span class="badge-b">Strong Margin</span></div>
        <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">TOTAL ASSETS</div><h2 style="color:#3D7BFF;margin:6px 0">${fmt(data.ca+data.nca)}</h2><span class="badge-b">Live Balance</span></div>
      </div>`;
  } else if(tab==='trends'){
    const ast=data.ca+data.nca, eq=data.eq, g=ast>0?Math.min(0.18,Math.max(0.06,data.margin/ast)):0.08;
    mainContent.innerHTML=`
      <div class="banner"><div style="font-size:15px;font-weight:700">📉 DESS GROUP FINANCIAL FORECASTING &amp; TRENDS</div><div style="font-size:12px;color:#5B6B8C;margin-top:4px">3-year capital and equity trajectory projected from live Balance Sheet totals</div></div>
      <div class="card"><h4 style="margin:0 0 10px">CAPITAL &amp; EQUITY FORECAST (ZAR)</h4><canvas id="lineC" height="110"></canvas></div>`;
    new Chart(lineC,{type:'line',data:{labels:['Current (Live)','Year +1 (Est.)','Year +2 (Est.)','Year +3 (Est.)'],datasets:[
      {label:'Consolidated Assets',data:[ast,ast*(1+g),ast*Math.pow(1+g,2),ast*Math.pow(1+g,3)],borderColor:'#0B4FD6',tension:.25},
      {label:'Shareholder Equity',data:[eq,eq*(1+g*1.15),eq*Math.pow(1+g*1.15,2),eq*Math.pow(1+g*1.15,3)],borderColor:'#FF7A1A',tension:.25}
    ]}});
  } else {
    const label=DEPTS.find(x=>x[0]===tab)?.[1]||'Department';
    if(!window._deptState){
      window._deptState={
        train:[
          ['Working at Heights (US 229998)','Maseru Rig Facility (Sea-Point)','Mpho Matsoso',14,'2024-11-25','Confirmed'],
          ['First Aid Level 1 & 2','Johannesburg Training Hub','K. Sithole',18,'2024-11-28','Pending'],
          ['Confined Space Entry','On-site Client Rig (Mines)','Mpho Matsoso',12,'2024-12-02','Confirmed'],
          ['Basic Fire Fighting & Evacuation','Maseru Rig Facility (Sea-Point)','Masechaba Raleie',20,'2024-12-05','Pending'],
          ['Scaffold Erector & Inspector','Johannesburg Training Hub','K. Sithole',10,'2024-12-09','Confirmed'],
          ['Fall Arrest & Rescue (US 229994)','Maseru Rig Facility (Sea-Point)','Mpho Matsoso',16,'2024-12-12','Confirmed']
        ],
        files:[
          ['Letseng Diamond Mine','Contractor Legal Safety File V4','2025-08-15','Rethabile Nkoe','Published'],
          ['Vodacom Lesotho Towers','Rigging Hazard Identification & Task Plan','2025-04-10','Dr. K. Maseli','Awaiting Approval'],
          ['Highveld Steel & Scaffold Ltd','Scaffolding Safety & Fall Protection Dossier','2025-03-20','Rethabile Nkoe','Draft'],
          ['LHDA Polihali Dam','Hydro Construction HSE File – Phase 2','2025-10-01','Dr. K. Maseli','Published'],
          ['Econet Telecom Lesotho','Telecommunications Mast Climbing File','2025-02-28','Rethabile Nkoe','Awaiting Approval']
        ],
        site:[
          ['Letseng Diamond Mining Pit Rig #3','Kamohelo Rantho','High Risk','2024-11-18','Passed'],
          ['Katse Dam Hydro Intake Inspection','Lisebo Mohapi','Low Risk','2024-11-28','Findings Open'],
          ['Maseru Mall Construction Extension','Kamohelo Rantho','Medium Risk','2024-11-21','Scheduled'],
          ['LHDA Polihali Dam Construction Zone','Kamohelo Rantho','High Risk','2024-10-17','Findings Open'],
          ['Highveld Steel SA Operations (JHB)','T. Molapo','High Risk','2024-11-05','Passed']
        ],
        env:[
          ['Water Use Licence (WUL) Monitoring','Maseru Regional Operations','2025-09-15','98% Compliant','Valid'],
          ['Air Quality & Dust Fall Emissions Permit','Katse Highlands Mining Corridor','2024-12-18','91% Compliant','Expiring Soon'],
          ['Environmental Noise Boundary Monitoring','Letseng Process Plant Boundary','2024-11-30','84% Review Due','Action Required'],
          ['Hazardous Chemical & Oil Waste Licence','SA Logistics Hub Depot','2025-11-30','96% Compliant','Valid']
        ],
        hr:[
          ['Mpho Matsoso','Lead Working-at-Heights Facilitator','Maseru Training Rig','Active On Duty','HR Manager (N. Lerotholi)'],
          ['Nthabiseng Lerotholi','Maseru Front Desk & Admin Head','Maseru Front Desk','Leave Pending (2-5 Dec)','Awaiting MD (Dr. K. Maseli)'],
          ['K. Sithole','First Aid & Emergency Trainer','Johannesburg Hub','Leave Pending (9-11 Dec)','Awaiting HR Manager'],
          ['Kamohelo Rantho','Senior Site SHE Inspector','Field Ops (Lesotho)','Active On Duty','HR Manager (N. Lerotholi)']
        ],
        it:[
          ['admin','Executive director approval sign-off','EXECUTIVE_ADMIN','Today 10:14','Verified','Lefa Molefe (Security Admin)'],
          ['sysadmin','Created new user account — lerato.ntsane','IT_ADMIN','2024-11-15 09:00','Pending Review','Awaiting Security Admin'],
          ['unknown_ip','Failed login attempt (3 incorrect passwords)','BLOCKED','Yesterday 22:05','Blocked','Lefa Molefe (Security Admin)']
        ],
        sales:[
          ['INV-2024-001','Maseru Construction Consortium','Working-at-Heights Certification','Maseru Branch',145000,'Paid'],
          ['INV-2024-002','Letseng Diamond Mine','Contractor Safety Files & Legal Register','Lesotho Highlands',280000,'Paid'],
          ['INV-2024-003','Econet Telecom Lesotho','Tower Climbing & Fall Arrest Training','Maseru HQ',95000,'Pending'],
          ['INV-2024-004','Vodacom Lesotho Tower Division','Comprehensive Site Compliance Audit','Maseru HQ',115000,'Paid'],
          ['INV-2024-005','Lesotho Highlands Dev Authority (LHDA)','HSE Site Audit & Hazard Identification','Katse Operations',185000,'Pending'],
          ['INV-2024-006','Standard Lesotho Bank Properties','Emergency Evacuation & Fire Safety Training','Maseru Branch',68000,'Overdue'],
          ['INV-2024-007','Frasers General Dealer','Warehouse Safety File Compilation','Maseru Branch',42000,'Paid']
        ]
      };
    }
    const st=window._deptState;
    if(tab==='sales'||tab==='fin'||tab==='client'){
      const invs=st.sales;
      const totRev=invs.reduce((a,r)=>a+r[4],0), totPaid=invs.filter(r=>r[5]==='Paid').reduce((a,r)=>a+r[4],0), totAr=totRev-totPaid;
      const kpiHtml=tab==='sales'?`
        <div class="kpis">
          <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">OPEN QUOTES</div><h2 style="color:#0B4FD6;margin:6px 0">27 Quotes</h2><span class="badge-b">+4 This Week</span></div>
          <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">WON THIS MONTH</div><h2 style="color:#FF7A1A;margin:6px 0">9 Accepted</h2><span class="badge-o">+2 From Target</span></div>
          <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">PIPELINE VALUE</div><h2 style="color:#3D7BFF;margin:6px 0">${fmt(totRev)}</h2><span class="badge-b">+14% Growth</span></div>
          <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">RENEWALS DUE</div><h2 style="color:#E5640A;margin:6px 0">12 Accounts</h2><span class="badge-o">Action Required</span></div>
        </div>
        <div class="card" style="margin-bottom:14px;display:flex;gap:8px;flex-wrap:wrap;align-items:center">
          <b style="color:#0B4FD6">+ Issue Service Invoice:</b>
          <input id="sCli" placeholder="Client (e.g. Letseng Mine)" style="width:190px">
          <select id="sSrv" style="width:210px"><option>Working-at-Heights Certification</option><option>Contractor Safety Files &amp; Legal Register</option><option>Comprehensive Site Compliance Audit</option></select>
          <input id="sAmt" placeholder="Amount (R)" type="number" style="width:120px">
          <select id="sStat" style="width:110px"><option>Pending</option><option>Paid</option></select>
          <button onclick="st.sales.unshift(['INV-2024-0'+(st.sales.length+1),sCli.value||'New Client',sSrv.value,'Maseru HQ',parseFloat(sAmt.value||50000),sStat.value]);showTab('sales')" style="padding:8px 16px;border:none;border-radius:8px;background:#FF7A1A;color:#fff;font-weight:700;cursor:pointer">Issue Invoice</button>
        </div>`:(tab==='fin'?`
        <div class="kpis">
          <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">OUTSTANDING AR</div><h2 style="color:#FF7A1A;margin:6px 0">${fmt(totAr)}</h2><span class="badge-o">Chase Accounts</span></div>
          <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">PAYMENTS RECEIVED</div><h2 style="color:#0B4FD6;margin:6px 0">${fmt(totPaid)}</h2><span class="badge-b">+10% Increase</span></div>
          <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">TOTAL INVOICED</div><h2 style="color:#3D7BFF;margin:6px 0">${fmt(totRev)}</h2><span class="badge-b">${invs.length} Invoices</span></div>
          <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">OUTSTANDING AP (GEAR)</div><h2 style="color:#E5640A;margin:6px 0">${fmt(data.cost)}</h2><span class="badge-o">Pending Vendors</span></div>
        </div>`:`
        <div class="kpis">
          <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">TRAINED STAFF</div><h2 style="color:#0B4FD6;margin:6px 0">38 Certified</h2><span class="badge-b">Valid Qualifications</span></div>
          <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">VALID CERTIFICATES</div><h2 style="color:#16A085;margin:6px 0">34 Current</h2><span class="badge-b">Zero Suspensions</span></div>
          <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">EXPIRING SOON</div><h2 style="color:#FF7A1A;margin:6px 0">4 Candidates</h2><span class="badge-o">Renewal Due</span></div>
          <div class="kpi"><div style="font-size:10.5px;color:#5B6B8C;font-weight:700">OPEN SITE ACTIONS</div><h2 style="color:#E5640A;margin:6px 0">3 Open</h2><span class="badge-o">Pending Verification</span></div>
        </div>`);
      mainContent.innerHTML=`
        <div class="banner"><div style="font-size:15px;font-weight:700">${label} <span class="role-pill">Active Role: ${user.role}</span></div><div style="font-size:12px;color:#5B6B8C;margin-top:4px">Win and retain clients, prepare quotes, manage bookings, and handle corporate accounts.</div></div>
        ${kpiHtml}
        <div class="card"><table><thead><tr><th>Invoice #</th><th>Client / Entity</th><th>HSE Service Description</th><th>Branch</th><th>Amount (ZAR)</th><th>Payment / Governance</th></tr></thead><tbody>${invs.map((r,i)=>`<tr><td><code><b>${r[0]}</b></code></td><td><b>${r[1]}</b></td><td>${r[2]}</td><td style="color:#0B4FD6">${r[3]}</td><td style="color:#0B4FD6;font-weight:700">${fmt(r[4])}</td><td><span class="${r[5]==='Paid'?'badge-b':'badge-o'}">${r[5]}</span><button onclick="window._deptState.sales[${i}][5]=window._deptState.sales[${i}][5]==='Paid'?'Pending':'Paid';showTab('${tab}')" style="margin-left:8px;padding:3px 10px;border:1px solid #DCE5F5;border-radius:6px;background:#fff;font-size:11px;font-weight:700;cursor:pointer">${r[5]==='Paid'?'Undo':'Mark Paid'}</button></td></tr>`).join('')}</tbody></table></div>`;
      return;
    }
    let formHtml='';
    if(tab==='train'){
      formHtml=`<div class="card" style="margin-bottom:14px;display:flex;gap:8px;flex-wrap:wrap;align-items:center">
        <b style="color:#0B4FD6">➕ Schedule Course:</b>
        <input id="cName" placeholder="Course Name (e.g. Heights US 229998)" style="width:230px">
        <select id="cVenue" style="width:210px"><option>Maseru Rig Facility (Sea-Point)</option><option>Johannesburg Training Hub</option><option>On-site Client Rig (Mines)</option></select>
        <input id="cTrainer" value="Mpho Matsoso" style="width:140px">
        <button onclick="st.train.unshift([cName.value||'Heights Refresher',cVenue.value,cTrainer.value,12,'2024-12-15','Pending']);showTab('train')" style="padding:8px 14px;border:none;border-radius:8px;background:#0B4FD6;color:#fff;font-weight:700;cursor:pointer">Schedule Course</button>
      </div>`;
    } else if(tab==='files'){
      formHtml=`<div class="card" style="margin-bottom:14px;display:flex;gap:8px;flex-wrap:wrap;align-items:center">
        <b style="color:#0B4FD6">➕ Build Safety File:</b>
        <input id="fComp" placeholder="Client Company" style="width:200px">
        <input id="fSpec" placeholder="Safety File Specification" style="width:230px">
        <button onclick="st.files.unshift([fComp.value||'New Client',fSpec.value||'ISO 45001 Safety File','2025-12-31','Rethabile Nkoe','Draft']);showTab('files')" style="padding:8px 14px;border:none;border-radius:8px;background:#0B4FD6;color:#fff;font-weight:700;cursor:pointer">Create File</button>
      </div>`;
    }
    const rows=st[tab]||data.accounts.slice(0,8).map(a=>[a.category,a.name,fmt(a.amount),'Active']);
    const actBtn=(r,i)=>{
      if(tab==='train'&&r[5]!=='Confirmed')return `<button onclick="window._deptState.train[${i}][5]='Confirmed';showTab('train')" style="margin-left:6px;padding:3px 9px;border:none;border-radius:6px;background:#0B4FD6;color:#fff;font-size:11px;font-weight:700;cursor:pointer">Confirm</button>`;
      if(tab==='files'&&r[4]!=='Published')return `<button onclick="window._deptState.files[${i}][4]='Published';showTab('files')" style="margin-left:6px;padding:3px 9px;border:none;border-radius:6px;background:#0B4FD6;color:#fff;font-size:11px;font-weight:700;cursor:pointer">Publish</button>`;
      if(tab==='site'&&r[4]!=='Passed')return `<button onclick="window._deptState.site[${i}][4]='Passed';showTab('site')" style="margin-left:6px;padding:3px 9px;border:none;border-radius:6px;background:#0B4FD6;color:#fff;font-size:11px;font-weight:700;cursor:pointer">Mark Passed</button>`;
      if(tab==='env'&&r[4]!=='Valid')return `<button onclick="window._deptState.env[${i}][4]='Valid';window._deptState.env[${i}][2]='2026-12-31';showTab('env')" style="margin-left:6px;padding:3px 9px;border:none;border-radius:6px;background:#0B4FD6;color:#fff;font-size:11px;font-weight:700;cursor:pointer">Renew</button>`;
      if(tab==='hr'&&r[3].includes('Pending'))return `<button onclick="window._deptState.hr[${i}][3]='Leave Approved';window._deptState.hr[${i}][4]='Approved by '+user.fullName;showTab('hr')" style="margin-left:6px;padding:3px 9px;border:none;border-radius:6px;background:#0B4FD6;color:#fff;font-size:11px;font-weight:700;cursor:pointer">Approve</button>`;
      if(tab==='it'&&r[4]==='Pending Review')return `<button onclick="window._deptState.it[${i}][4]='Verified';window._deptState.it[${i}][5]=user.fullName;showTab('it')" style="margin-left:6px;padding:3px 9px;border:none;border-radius:6px;background:#0B4FD6;color:#fff;font-size:11px;font-weight:700;cursor:pointer">Verify</button>`;
      return '';
    };
    mainContent.innerHTML=`
      <div class="banner"><div style="font-size:15px;font-weight:700">${label} <span class="role-pill">Active Role: ${user.role}</span></div><div style="font-size:12px;color:#5B6B8C;margin-top:4px">Departmental workspace synced with DESS Group governance and branch visibility rules.</div></div>
      ${formHtml}
      <div class="card"><table><tbody>${rows.map((r,i)=>{const s=r[r.length-1];const ok=['Confirmed','Published','Passed','Valid','Active On Duty','Verified','Active','Leave Approved'].includes(s);return `<tr>${r.slice(0,-1).map((c,ci)=>`<td>${ci===0?'<b>'+c+'</b>':c}</td>`).join('')}<td><span class="${ok?'badge-b':'badge-o'}">${s}</span>${actBtn(r,i)}</td></tr>`;}).join('')}</tbody></table></div>`;
  }
}
async function addAcc(){
  if(!bName.value||!bAmt.value)return;
  await fetch('/api/balance-sheet',{method:'POST',body:JSON.stringify({category:bCat.value,name:bName.value,amount:parseFloat(bAmt.value)})});
  data=await (await fetch('/api/data')).json();
  showTab('ledger');
}
async function delAcc(name){
  await fetch('/api/balance-sheet/delete',{method:'POST',body:JSON.stringify({name})});
  data=await (await fetch('/api/data')).json();
  showTab('ledger');
}
</script>
</body></html>
""";
}
