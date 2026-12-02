import { spawnSync } from "node:child_process";
import { mkdirSync, mkdtempSync, readdirSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { tmpdir } from "node:os";

const tools = fileURLToPath(new URL("./", import.meta.url));
const pack = fileURLToPath(new URL("../", import.meta.url));
const work = mkdtempSync(join(tmpdir(), "thu-thanh-assets-"));
const classes = join(work, "classes");
mkdirSync(classes);

function run(program, args) {
    const result = spawnSync(program, args, { stdio: "inherit" });
    if (result.error) throw result.error;
    if (result.status !== 0) throw new Error(`${program} exited with code ${result.status}`);
}

const javaSources = readdirSync(tools).filter(file => file.endsWith(".java")).map(file => join(tools, file));
run("javac", ["-encoding", "UTF-8", "--release", "17", "-d", classes, ...javaSources]);
const towerData = join(work, "towers.json");
const fxData = join(work, "effects.json");
const jeepData = join(work, "jeep.json");
const java = ["-Xmx512m", "-Djava.awt.headless=true", "-cp", classes];
run("java", [...java, "tdreview.RenderJeep", pack, jeepData]);
run("java", [...java, "tdreview.RenderTowers", pack, towerData]);
run("java", [...java, "tdreview.RenderEffects", pack, fxData]);

const manifestPath = join(pack, "manifest.json");
const manifest = JSON.parse(readFileSync(manifestPath, "utf8"));
const towers = JSON.parse(readFileSync(towerData, "utf8"));
for (const [key, metadata] of Object.entries(towers)) Object.assign(manifest.sprites[key], metadata);
manifest.effects = JSON.parse(readFileSync(fxData, "utf8"));
const jeep = JSON.parse(readFileSync(jeepData, "utf8"));
manifest.rigs.jeep = jeep.rig;
manifest.sprites[jeep.rig.base] = jeep.base;
manifest.sprites[jeep.rig.upper] = jeep.upper;
manifest.sprites.jeep.scale = jeep.base.scale;
delete manifest.sprites["jeep-gunner"];
delete manifest.sprites["jeep-station"];
const output = JSON.stringify(manifest, null, 2);
writeFileSync(manifestPath, output + "\n");
writeFileSync(join(pack, "model-data.js"), "const paintedPack = " + output + ";\n");
