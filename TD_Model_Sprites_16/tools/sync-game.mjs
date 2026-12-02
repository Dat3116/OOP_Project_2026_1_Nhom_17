import { copyFileSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

const pack = fileURLToPath(new URL("../", import.meta.url));
const output = fileURLToPath(new URL("../../src/resources/models/reviewed/", import.meta.url));
const data = JSON.parse(readFileSync(join(pack, "manifest.json"), "utf8"));
mkdirSync(join(output, "models"), { recursive: true });
mkdirSync(join(output, "effects"), { recursive: true });

const properties = [];
const add = (key, value) => properties.push(`${key}=${value}`);
const gameSprites = new Set([data.friendlySoldier]);
for (const [name, sprite] of Object.entries(data.towerTypes)) {
    add(`towerTypes.${name}`, sprite);
    gameSprites.add(sprite);
}
for (const [name, sprite] of Object.entries(data.enemyTypes)) {
    // The Java game draws vehicles using the separate rig layers.
    if (data.rigs[sprite]) continue;
    add(`enemyTypes.${name}`, sprite);
    gameSprites.add(sprite);
}
for (const [name, { base, upper }] of Object.entries(data.rigs)) {
    add(`rigs.${name}`, `${base},${upper}`);
    gameSprites.add(base);
    gameSprites.add(upper);
}
for (const [name, sprite] of Object.entries(data.sprites)) {
    if (!gameSprites.has(name)) continue;
    copyFileSync(join(pack, sprite.file), join(output, sprite.file));
    add(`sprite.${name}`, [sprite.file, sprite.scale, sprite.frameCount ?? data.directions].join(","));
    for (const marks of ["muzzles", "mounts"]) {
        if (sprite[marks]) add(`sprite.${name}.${marks}`, sprite[marks].map(pair => pair.join(",")).join(";"));
    }
}
for (const [name, { round, impact }] of Object.entries(data.effects)) {
    for (const asset of [round, impact]) copyFileSync(join(pack, asset.file), join(output, asset.file));
    add(`round.${name}`, [round.file, ...round.nose].join(","));
    add(`impact.${name}`, [impact.file, impact.frames, impact.columns, impact.cell, ...impact.anchor].join(","));
}
writeFileSync(join(output, "assets.properties"), properties.join("\n") + "\n");
