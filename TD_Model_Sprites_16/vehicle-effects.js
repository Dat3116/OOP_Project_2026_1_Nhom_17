"use strict";

const weaponPresentation = {
    tank: { round: "tank", impact: "tank", speed: .51, arc: 3, roundSize: 41, hitSize: 101, life: .90,
        name: "Xe tăng · đạn pháo" },
    jeep: { round: "jeep", impact: "jeep", speed: .27, arc: 0, roundSize: 26, hitSize: 57, life: .25,
        name: "Xe súng máy · đạn thường" },
    radar: { round: "radar", impact: "radar", speed: .92, arc: 26, roundSize: 61, hitSize: 104, life: 1.02,
        name: "Radar · tên lửa đối không" },
    mortar: { round: "mortar", impact: "mortar", speed: 1.03, arc: 126, roundSize: 42, hitSize: 94, life: 1.12,
        name: "Cối 82 · đạn quỹ đạo cong" },
    artillery: { round: "artillery", impact: "artillery", speed: .73, arc: 57, roundSize: 49, hitSize: 153, life: 1.2,
        name: "Pháo 105 · đạn pháo" },
    aircraft: { round: "mortar", impact: "artillery", speed: .68, arc: 0, roundSize: 45, hitSize: 122, life: 1.02,
        name: "Máy bay · thả bom" }
};

async function loadEffects() {
    const entries = await Promise.all(Object.keys(weaponPresentation).map(async id => {
        const spec = weaponPresentation[id];
        const round = paintedPack.effects[spec.round].round;
        const impact = paintedPack.effects[spec.impact].impact;
        const [roundImage, impactImage] = await Promise.all([load(round.file), load(impact.file)]);
        return [id, { round: { ...round, image: roundImage }, impact: { ...impact, image: impactImage } }];
    }));
    return Object.fromEntries(entries);
}

function projectilePoint(shot, elapsed, end = shot.goal) {
    const t = Math.min(1, Math.max(0, elapsed / shot.spec.speed)), dx = end.x - shot.origin.x, dy = end.y - shot.origin.y;
    const drop = shot.id === "aircraft" ? t * t : t;
    return {
        x: shot.origin.x + dx * t,
        y: shot.origin.y + dy * drop - 4 * shot.spec.arc * t * (1 - t),
        heading: Math.atan2(shot.id === "aircraft" ? 2 * dy * t : dy - 4 * shot.spec.arc * (1 - 2 * t), dx)
    };
}

function drawShot(ctx, shot, elapsed, textures, end = shot.goal) {
    if (elapsed < shot.spec.speed) {
        const p = projectilePoint(shot, elapsed, end);
        const { image, nose } = textures.round;
        const scale = shot.spec.roundSize / image.width;
        ctx.save();
        ctx.translate(p.x, p.y);
        ctx.rotate(p.heading);
        ctx.drawImage(image, -nose[0] * scale, -nose[1] * scale, image.width * scale, image.height * scale);
        ctx.restore();
        return;
    }

    const t = (elapsed - shot.spec.speed) / shot.spec.life;
    if (t >= 1) return;
    const { image, frames, columns, cell, anchor } = textures.impact;
    const frame = Math.min(frames - 1, Math.floor(t * frames));
    const size = shot.spec.hitSize, scale = size / cell;
    ctx.drawImage(image, (frame % columns) * cell, Math.floor(frame / columns) * cell, cell, cell,
        end.x - anchor[0] * scale, end.y - anchor[1] * scale, size, size);
}
