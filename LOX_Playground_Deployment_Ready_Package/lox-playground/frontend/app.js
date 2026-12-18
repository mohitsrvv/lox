const API_URL = localStorage.getItem("LOX_API_URL") || "https://YOUR-JAVA-API-URL/api/run";
const source = document.getElementById("source");
const output = document.getElementById("output");
const runBtn = document.getElementById("run");
const statusEl = document.getElementById("status");
const initial = source.value;
const examples = {
  arithmetic: 'print 1 + 2 * 3;\nprint (1 + 2) * 3;\nprint 10 / 2 - 1;',
  scope: 'var message = "outer";\n{\n  var message = "inner";\n  print message;\n}\nprint message;',
  condition: 'var score = 82;\nif (score >= 50) {\n  print "Pass";\n} else {\n  print "Try again";\n}',
  loop: 'var count = 1;\nwhile (count <= 5) {\n  print count;\n  count = count + 1;\n}'
};
async function run() {
  runBtn.disabled = true; statusEl.textContent = "Running…";
  output.textContent = "Executing on the Java interpreter…";
  try {
    if (API_URL.includes("YOUR-JAVA-API-URL")) throw new Error("Deployment setup needed: set API_URL in frontend/app.js to your deployed Java API URL.");
    const response = await fetch(API_URL, {method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify({source:source.value})});
    const data = await response.json();
    if (!response.ok) throw new Error(data.error || `Request failed (${response.status})`);
    output.textContent = data.error ? `Error: ${data.error}` : (data.output || "(Program finished with no printed output.)");
    statusEl.textContent = data.error ? "Runtime error" : "Finished";
  } catch (e) { output.textContent = e.message; statusEl.textContent = "Not connected"; }
  finally { runBtn.disabled = false; }
}
runBtn.addEventListener("click", run);
document.getElementById("reset").addEventListener("click",()=>{source.value=initial;output.textContent="Editor reset.";statusEl.textContent="Ready";});
document.getElementById("clear").addEventListener("click",()=>{output.textContent="Console cleared.";});
document.querySelectorAll("[data-example]").forEach(btn=>btn.addEventListener("click",()=>{source.value=examples[btn.dataset.example];statusEl.textContent="Example loaded";}));
document.addEventListener("keydown",e=>{if((e.ctrlKey||e.metaKey)&&e.key==="Enter"){e.preventDefault();run();}});
