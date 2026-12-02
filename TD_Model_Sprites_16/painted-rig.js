"use strict";

const paintedRigs = paintedPack.rigs;

async function loadPaintedSprites() {
    const pairs = await Promise.all(Object.entries(paintedPack.sprites).map(async ([id, sprite]) => {
        return [id, { ...sprite, atlas: await load(sprite.file) }];
    }));
    return new Map(pairs);
}

function paintSprite(ctx, sprite, index, x, y, zoom = 1) {
    const { cell, columns, anchorX, anchorY } = paintedPack;
    const frame = sprite.frameCount === 1 ? 0 : index;
    const scale = sprite.scale * zoom;
    ctx.drawImage(sprite.atlas, frame % columns * cell, Math.floor(frame / columns) * cell, cell, cell,
        x - anchorX * scale, y - anchorY * scale, cell * scale, cell * scale);
}

function spriteMark(sprite, pixel, point, zoom = 1) {
    const scale = sprite.scale * zoom;
    return { x: point.x + pixel[0] * scale, y: point.y + pixel[1] * scale };
}

function vehiclePose(spriteSet, item, weaponHeading, zoom = 1) {
    const rig = paintedRigs[item.id];
    const chassis = spriteSet.get(rig.base), weapon = spriteSet.get(rig.upper);
    const chassisIndex = direction(item.heading), weaponIndex = direction(weaponHeading);
    const mount = spriteMark(chassis, chassis.mounts[chassisIndex], item, zoom);
    const muzzle = spriteMark(weapon, weapon.muzzles[weaponIndex], mount, zoom);
    return { chassis, weapon, chassisIndex, weaponIndex, mount, muzzle };
}

function paintVehicle(ctx, spriteSet, item, weaponHeading, zoom = 1) {
    const pose = vehiclePose(spriteSet, item, weaponHeading, zoom);
    paintSprite(ctx, pose.chassis, pose.chassisIndex, item.x, item.y, zoom);
    paintSprite(ctx, pose.weapon, pose.weaponIndex, pose.mount.x, pose.mount.y, zoom);
}

function aimAt(from, goal) {
    return Math.atan2(goal.y - from.y, goal.x - from.x);
}

function paintedShotOrigin(spriteSet, id, source, target) {
    if (paintedRigs[id]) return vehiclePose(spriteSet, source, aimAt(source, target)).muzzle;
    if (id === "aircraft") return { x: source.x, y: source.y - source.altitude + 5 };
    const sprite = spriteSet.get(id), index = direction(aimAt(source, target));
    return spriteMark(sprite, sprite.muzzles[index], source);
}
