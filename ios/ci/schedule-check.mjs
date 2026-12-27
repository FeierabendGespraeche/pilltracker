// Prints every reminder slot that the shared web UI (index.html) computes, for comparison with Swift.
// Usage: node schedule-check.mjs index.html data.json FROM TO
import fs from "node:fs";
const [, , html, dataPath, from, to] = process.argv;
const src = fs.readFileSync(html, "utf8");
const a = src.indexOf("/* ---------- Date helpers"), b = src.indexOf("/* ---------- State & rendering");
if (a < 0 || b < 0) throw new Error("markers not found in index.html");
const data = JSON.parse(fs.readFileSync(dataPath, "utf8"));
const run = new Function("data", "from", "to", src.slice(a, b) + `
  const out = [];
  for (let d = from; d <= to; d = addDays(d, 1))
    for (const x of dosesOn(data, d)) if (x.med.remind !== false) out.push(x.med.id + " " + x.slot + " " + x.ts);
  return out.sort();`);
process.stdout.write(run(data, from, to).join("\n") + "\n");
