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
<title>DESS Group — Daily Environmental Safety Solutions</title>
<script src="https://cdn.jsdelivr.net/npm/chart.js"></script>
<style>
  body{margin:0;font-family:'Segoe UI',sans-serif;background:#F4F8FF;color:#0A1F44}
  .login-wrap{min-height:100vh;display:flex;align-items:center;justify-content:center;padding:20px}
  .login-card{display:flex;max-width:860px;width:100%;background:#fff;border-radius:20px;box-shadow:0 20px 50px rgba(11,79,214,.12);overflow:hidden;border:1px solid #DCE5F5}
  .brand{width:42%;background:linear-gradient(135deg,#0B4FD6,#062B7A);color:#fff;padding:38px;display:flex;flex-direction:column;justify-content:space-between}
  .form-pane{flex:1;padding:38px}
  label{display:block;font-size:11px;font-weight:700;color:#5B6B8C;margin:12px 0 4px}
  input,select{width:100%;padding:10px 12px;border:1px solid #DCE5F5;border-radius:10px;font-size:13px;box-sizing:border-box}
  .btn{width:100%;margin-top:18px;padding:12px;border:none;border-radius:10px;background:linear-gradient(90deg,#FF7A1A,#E5640A);color:#fff;font-weight:700;font-size:14px;cursor:pointer}
  .err{color:#C73232;font-size:12px;font-weight:700;margin-top:8px}
  .app{display:none;min-height:100vh}
  .topbar{background:#fff;padding:14px 24px;border-bottom:1px solid #DCE5F5;display:flex;justify-content:space-between;align-items:center}
  .main{max-width:1200px;margin:20px auto;padding:0 20px}
  .kpis{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:14px;margin-bottom:18px}
  .card{background:#fff;border:1px solid #DCE5F5;border-radius:14px;padding:16px}
  .charts{display:grid;grid-template-columns:1.3fr 1fr;gap:16px;margin-bottom:18px}
  table{width:100%;border-collapse:collapse;font-size:13px}
  th,td{padding:10px;border-bottom:1px solid #EDF2F7;text-align:left}
  th{color:#5B6B8C;font-size:11px;text-transform:uppercase}
  @media(max-width:760px){.login-card{flex-direction:column}.brand{width:auto}.charts{grid-template-columns:1fr}}
</style>
</head>
<body>
<div id="loginView" class="login-wrap">
  <div class="login-card">
    <div class="brand">
      <div><h2 style="margin:0">DESS Group</h2><small style="opacity:.85">Daily Environmental Safety Solutions</small></div>
      <div><h1 style="margin:0;font-size:30px">Safe sites.<br><span style="color:#FFB070;font-style:italic">Certified people.</span></h1></div>
      <div style="font-size:12px;opacity:.85">✓ Accredited HSE &nbsp;|&nbsp; SA &amp; Maseru</div>
    </div>
    <div class="form-pane">
      <h2 style="margin:0 0 4px">Account Sign In</h2>
      <p style="margin:0 0 14px;color:#5B6B8C;font-size:12.5px">Enter your department credentials to access the workspace.</p>
      <label>ASSIGNED ROLE</label>
      <select id="roleSel" onchange="syncCreds()">
        <option value="md|md123">1. Managing Director — Executive / Management</option>
        <option value="train.mgr|train123">4. Training Manager — Training Dept</option>
        <option value="comp.mgr|safety123">7. Compliance Manager — Safety Files</option>
        <option value="hse.mgr|site123">11. HSE Operations Manager — Site Operations</option>
        <option value="env.mgr|env123">13. Environmental Manager — Environmental</option>
        <option value="sales.mgr|sales123">15. Sales Manager — Sales &amp; Client Services</option>
        <option value="fin.mgr|finance123">18. Finance Manager — Finance Department</option>
        <option value="hr.mgr|hr123">21. HR Manager — HR &amp; Maseru Admin</option>
        <option value="sysadmin|it123">24. System Administrator — IT &amp; System Admin</option>
        <option value="sec.admin|it123">25. Security Administrator — IT &amp; System Admin</option>
        <option value="client|client123">26. Client Admin — External Portals</option>
      </select>
      <label>LOGIN USERNAME</label><input id="u" value="md">
      <label>OFFICE / BRANCH</label><select><option>Both Branches (Consolidated)</option><option>Maseru Regional Office (Sea-Point)</option><option>South Africa Operations Hub</option></select>
      <label>SECURITY PASSWORD</label><input id="p" type="password" value="md123">
      <button class="btn" onclick="doLogin()">Sign In to Portal →</button>
      <div id="err" class="err"></div>
    </div>
  </div>
</div>

<div id="appView" class="app">
  <div class="topbar">
    <div><strong>DESS GROUP</strong> • Daily Environmental Safety Solutions</div>
    <div><span id="who" style="font-weight:700;color:#0B4FD6;margin-right:12px"></span><button onclick="location.reload()" style="padding:6px 12px;border-radius:8px;border:1px solid #DCE5F5;background:#fff;cursor:pointer">Sign Out</button></div>
  </div>
  <div class="main">
    <div class="kpis">
      <div class="card"><div style="font-size:11px;color:#5B6B8C;font-weight:700">TOTAL REVENUE</div><h2 id="kRev" style="color:#0B4FD6;margin:6px 0 0">R 0</h2></div>
      <div class="card"><div style="font-size:11px;color:#5B6B8C;font-weight:700">NET MARGIN</div><h2 id="kMar" style="color:#FF7A1A;margin:6px 0 0">R 0</h2></div>
      <div class="card"><div style="font-size:11px;color:#5B6B8C;font-weight:700">TOTAL ASSETS</div><h2 id="kAst" style="color:#0B4FD6;margin:6px 0 0">R 0</h2></div>
      <div class="card"><div style="font-size:11px;color:#5B6B8C;font-weight:700">TOTAL EQUITY</div><h2 id="kEq" style="color:#16A085;margin:6px 0 0">R 0</h2></div>
    </div>
    <div class="charts">
      <div class="card"><h4 style="margin:0 0 10px">CONSOLIDATED REVENUE, COLLECTIONS &amp; MARGIN (ZAR)</h4><canvas id="barC"></canvas></div>
      <div class="card"><h4 style="margin:0 0 10px">CONSOLIDATED CAPITAL ALLOCATION</h4><canvas id="pieC"></canvas></div>
    </div>
    <div class="card">
      <h4 style="margin:0 0 10px">BALANCE SHEET LEDGER (LIVE)</h4>
      <div style="display:flex;gap:8px;margin-bottom:12px;flex-wrap:wrap">
        <select id="bCat" style="width:190px"><option>Current Assets</option><option>Non-Current Assets</option><option>Current Liabilities</option><option>Non-Current Liabilities</option><option>Equity</option></select>
        <input id="bName" placeholder="Account Name" style="width:240px">
        <input id="bAmt" placeholder="Amount (R)" type="number" style="width:140px">
        <button onclick="addAcc()" style="padding:8px 16px;border:none;border-radius:8px;background:#0B4FD6;color:#fff;font-weight:700;cursor:pointer">Save Account</button>
      </div>
      <table><thead><tr><th>Category</th><th>Account Name</th><th>Amount (ZAR)</th></tr></thead><tbody id="tbl"></tbody></table>
    </div>
  </div>
</div>

<script>
const fmt=n=>'R '+Math.round(n).toLocaleString('en-US');
function syncCreds(){const [u,p]=document.getElementById('roleSel').value.split('|');document.getElementById('u').value=u;document.getElementById('p').value=p;}
async function doLogin(){
  const res=await fetch('/api/login',{method:'POST',body:JSON.stringify({username:u.value,password:p.value})});
  const d=await res.json();
  if(!d.ok){err.textContent='❌ '+d.error;return;}
  who.textContent=d.fullName+' ('+d.role+')';
  loginView.style.display='none';appView.style.display='block';
  loadData();
}
let barChart,pieChart;
async function loadData(){
  const d=await (await fetch('/api/data')).json();
  kRev.textContent=fmt(d.rev);kMar.textContent=fmt(d.margin);kAst.textContent=fmt(d.ca+d.nca);kEq.textContent=fmt(d.eq);
  tbl.innerHTML=d.accounts.map(a=>`<tr><td>${a.category}</td><td><b>${a.name}</b></td><td>${fmt(a.amount)}</td></tr>`).join('');
  if(barChart)barChart.destroy();if(pieChart)pieChart.destroy();
  barChart=new Chart(barC,{type:'bar',data:{labels:['HSE Billed','Collected','Gear Costs','Net Margin'],datasets:[{data:[d.rev,d.col,d.cost,d.margin],backgroundColor:['#0B4FD6','#16A085','#E05D00','#FF7A1A'],borderRadius:8}]},options:{plugins:{legend:{display:false}}}});
  pieChart=new Chart(pieC,{type:'pie',data:{labels:['Current Assets','Non-Current Assets','Current Liabilities','Equity'],datasets:[{data:[d.ca,d.nca,d.cl,d.eq],backgroundColor:['#0B4FD6','#3D7BFF','#FF7A1A','#6366F1']}]}});
}
async function addAcc(){
  if(!bName.value||!bAmt.value)return;
  await fetch('/api/balance-sheet',{method:'POST',body:JSON.stringify({category:bCat.value,name:bName.value,amount:parseFloat(bAmt.value)})});
  bName.value='';bAmt.value='';loadData();
}
</script>
</body></html>
""";
}
