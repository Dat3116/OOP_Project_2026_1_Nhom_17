"use strict";

const $ = id => document.getElementById(id);
const TAU = Math.PI * 2;
const DIRECTIONS = paintedPack.directions;
const WIDTH = 1280;
const modelById = new Map(review.sprites.map(model => [model.id, model]));
const imageCache = new Map();

function direction(heading) {
    return (Math.round(heading * DIRECTIONS / TAU) + DIRECTIONS) % DIRECTIONS;
}

function sampleRoad(nodes, distance) {
    const d = Math.min(Math.max(0, distance), nodes[nodes.length - 1][3]);
    let low = 0, high = nodes.length - 2;
    while (low < high) {
        const mid = (low + high + 1) >> 1;
        if (nodes[mid][3] <= d) low = mid;
        else high = mid - 1;
    }
    const a = nodes[low], b = nodes[low + 1], blend = (d - a[3]) / (b[3] - a[3]);
    return { x: a[0] + (b[0] - a[0]) * blend, y: a[1] + (b[1] - a[1]) * blend,
        heading: a[2], travel: d, altitude: 0, layer: 0 };
}

function aircraft(time) {
    const speed = 174, distance = WIDTH + 210, pass = distance / speed, turn = 1.3;
    let elapsed = time % (2 * (pass + turn));
    const west = elapsed >= pass + turn;
    if (west) elapsed -= pass + turn;
    const progress = Math.min(distance, elapsed * speed);
    const x = west ? WIDTH + 105 - progress : progress - 105;
    const y = 348 + 39 * Math.sin(x * Math.PI / WIDTH);
    const slope = 39 * Math.PI / WIDTH * Math.cos(x * Math.PI / WIDTH);
    return { id: "aircraft", x, y, heading: Math.atan2(west ? -slope : slope, west ? -1 : 1),
        travel: -1, altitude: 80, layer: 2 };
}

function load(url) {
    if (!imageCache.has(url)) {
        imageCache.set(url, new Promise((resolve, reject) => {
            const image = new Image();
            image.onload = () => resolve(image);
            image.onerror = () => reject(new Error(url));
            image.src = url;
        }));
    }
    return imageCache.get(url);
}

function drawArrow(ctx, item) {
    const { heading: angle, x } = item;
    const y = item.y - item.altitude + 2, c = Math.cos(angle), s = Math.sin(angle);
    const size = item.id === "tank" ? 52 : item.id === "jeep" || item.altitude > 0 ? 45 : 24;
    ctx.save();
    ctx.translate(x, y);
    ctx.transform(c, s, -s, c, 0, 0);
    ctx.beginPath();
    ctx.moveTo(size, 0);
    ctx.lineTo(size + 18, 0);
    ctx.moveTo(size + 12, -5);
    ctx.lineTo(size + 18, 0);
    ctx.lineTo(size + 12, 5);
    ctx.lineCap = "round";
    ctx.lineJoin = "round";
    ctx.lineWidth = 5;
    ctx.strokeStyle = "#292217";
    ctx.stroke();
    ctx.lineWidth = 2.6;
    ctx.strokeStyle = "#ffe493";
    ctx.stroke();
    ctx.restore();
}

function getScene(seconds) {
    const scene = review.fixed.map(item => ({ ...item }));
    for (const [index, [id, route, start, speed]] of review.tracks.entries()) {
        scene.push({ id, index, ...sampleRoad(review.roads[route], start + speed * seconds) });
    }
    scene.push(aircraft(seconds + 2.8));
    return scene;
}

function groundTarget(scene, choice) {
    return scene.find(item => item.id === (choice === "trench" ? "defender" : "machine-gun"));
}

function fireTarget(id, scene, source, choice) {
    if (id === "tank" || id === "jeep" || id === "aircraft") return groundTarget(scene, choice);
    if (id === "radar") return scene.find(item => item.id === "aircraft");
    const tanks = scene.filter(item => item.id === "tank");
    return tanks.reduce((nearest, candidate) =>
        Math.hypot(candidate.x - source.x, candidate.y - source.y)
            < Math.hypot(nearest.x - source.x, nearest.y - source.y) ? candidate : nearest);
}

function impactPoint(id, target) {
    return { x: target.x, y: target.y - target.altitude + (id === "jeep" ? -6 : 0) };
}

function drawAimLine(ctx, source, goal) {
    ctx.save();
    ctx.setLineDash([5, 5]);
    ctx.lineWidth = 1.25;
    ctx.strokeStyle = "rgba(226, 215, 161, .83)";
    ctx.beginPath();
    ctx.moveTo(source.x, source.y);
    ctx.lineTo(goal.x, goal.y);
    ctx.stroke();
    ctx.restore();
}

async function start() {
    const ctx = $("map").getContext("2d"), stage = $("stage").getContext("2d");
    const time = $("time"), vectors = $("vectors"), entity = $("entity"), angle = $("angle");
    const weapon = $("weapon"), target = $("target"), fire = $("fire"), aimAngle = $("aimAngle");
    const crewMarks = $("crewMarks"), stageCanvas = $("stage");
    const controls = [$("play"), time, vectors, entity, angle, $("next"), $("prev"), weapon, target, fire, aimAngle, crewMarks];
    for (const control of controls) control.disabled = true;
    ctx.imageSmoothingQuality = "high";
    stage.imageSmoothingQuality = "high";
    const [map, shadow, effects, sprites] = await Promise.all([
        load("map.png"), load("shadow.png"), loadEffects(), loadPaintedSprites()
    ]);
    for (const model of review.sprites) {
        const option = document.createElement("option");
        option.value = model.id;
        option.textContent = sprites.get(model.id).name;
        entity.append(option);
    }
    for (const [id, spec] of Object.entries(weaponPresentation)) {
        const option = document.createElement("option");
        option.value = id;
        option.textContent = spec.name;
        weapon.append(option);
    }
    entity.value = "artillery";
    weapon.value = "artillery";
    time.max = review.duration;
    let playing = false, seconds = Number(time.value), previous = 0, drag = null;
    let currentShot = null, animationFrame = 0;

    function drawMap(now = performance.now()) {
        ctx.drawImage(map, 0, 0);
        const scene = getScene(seconds);
        const goal = groundTarget(scene, target.value);
        const flight = scene.find(item => item.id === "aircraft");
        if (currentShot) {
            const source = scene.find(item => item.id === currentShot.id);
            if (source && source.travel < 0 && source.altitude === 0) {
                source.heading = currentShot.heading;
            }
        }
        scene.sort((a, b) => a.layer - b.layer || a.y - b.y);
        for (const item of scene) {
            const model = modelById.get(item.id);
            ctx.globalAlpha = item.altitude > 0 ? .52 : 1;
            ctx.drawImage(shadow, item.x - model.shadowW / 2 + 3, item.y - model.shadowH / 2 + 3,
                model.shadowW, model.shadowH);
        }
        ctx.globalAlpha = 1;
        for (const item of scene) {
            const model = modelById.get(item.id), sprite = sprites.get(item.id);
            if (paintedRigs[item.id]) {
                const isFiring = currentShot?.id === item.id && currentShot.sourceIndex === item.index;
                paintVehicle(ctx, sprites, item, isFiring ? currentShot.heading : aimAt(item, impactPoint(item.id, goal)));
                continue;
            }
            const rise = model.walk && item.travel >= 0 ? Math.abs(Math.sin(item.travel / 3.4)) * 1.5 : 0;
            paintSprite(ctx, sprite, direction(item.heading), item.x, item.y - item.altitude - rise);
        }
        if (vectors.checked) {
            for (const item of scene) {
                if (item.travel >= 0 || item.altitude > 0) drawArrow(ctx, item);
                if ((item.id === "tank" || item.id === "jeep") && item.index < 2) {
                    const contact = impactPoint(item.id, goal);
                    drawAimLine(ctx, paintedShotOrigin(sprites, item.id, item, contact), contact);
                }
            }
        }
        if (currentShot) {
            const elapsed = (now - currentShot.started) / 1000;
            const lastBullet = currentShot.id === "jeep" ? .16 : 0;
            if (elapsed >= currentShot.spec.speed + currentShot.spec.life + lastBullet) {
                currentShot = null;
            } else {
                if (currentShot.id === "radar" && !currentShot.reachedTarget) {
                    currentShot.goal = impactPoint("radar", flight);
                    currentShot.reachedTarget = elapsed >= currentShot.spec.speed;
                }
                drawShot(ctx, currentShot, elapsed, effects[currentShot.id]);
                if (currentShot.id === "jeep") {
                    for (const delay of [.08, .16]) {
                        if (elapsed > delay) drawShot(ctx, currentShot, elapsed - delay, effects.jeep);
                    }
                }
            }
        }
    }

    function drawInspector() {
        const model = modelById.get(entity.value), sprite = sprites.get(model.id), index = Number(angle.value);
        const rig = paintedRigs[model.id];
        const fixed = sprite.frameCount === 1;
        $("directionControls").hidden = fixed;
        $("crewControl").hidden = !sprite.crew;
        $("crewNames").hidden = !sprite.crew || !crewMarks.checked;
        stageCanvas.classList.toggle("fixed", fixed);
        stageCanvas.setAttribute("aria-label", fixed ? "Trại lính ở góc cố định" : "Kéo ngang để xoay model");
        $("directionHint").textContent = fixed ? "Góc cố định theo mẫu đã chọn." : "Kéo ngang hoặc dùng thanh trượt để xoay.";
        stage.clearRect(0, 0, 300, 300);
        stage.drawImage(shadow, 83, 216, 134, 39);
        $("aimControls").hidden = !rig;
        $("directionLabel").textContent = rig ? "Hướng thân xe" : "Hướng model";
        angle.setAttribute("aria-label", $("directionLabel").textContent);
        if (rig) {
            const aim = Number(aimAngle.value);
            $("aimText").value = `${aim * paintedPack.stepDegrees}°`;
            paintVehicle(stage, sprites, { id: model.id, x: 150, y: 226, heading: index * TAU / DIRECTIONS },
                aim * TAU / DIRECTIONS, model.id === "tank" ? 1.92 : 2.16);
            $("baseAtlas").href = sprites.get(rig.base).file;
            $("upperAtlas").href = sprites.get(rig.upper).file;
        } else {
            const aircraft = model.id === "aircraft";
            const origin = { x: 150, y: aircraft ? 140 : 226 };
            const zoom = model.walk ? 5.0 : aircraft ? 1.65 : 2.0;
            paintSprite(stage, sprite, index, origin.x, origin.y, zoom);
            if (sprite.crew && crewMarks.checked) {
                $("crewNames").textContent = sprite.crew.map((seat, n) => `${n + 1}. ${seat.role}`).join("  ·  ");
                sprite.crew.forEach((seat, n) => {
                    const head = spriteMark(sprite, seat.head[index], origin, zoom);
                    stage.beginPath();
                    stage.arc(head.x, head.y - 11, 8, 0, TAU);
                    stage.fillStyle = n === 0 ? "#ead09a" : "#acc8a3";
                    stage.fill();
                    stage.strokeStyle = "#33271a";
                    stage.lineWidth = 1;
                    stage.stroke();
                    stage.fillStyle = "#33271a";
                    stage.font = "bold 10px system-ui";
                    stage.textAlign = "center";
                    stage.textBaseline = "middle";
                    stage.fillText(n + 1, head.x, head.y - 11);
                });
            }
        }
        $("angleText").value = `${index + 1}/${DIRECTIONS} · ${index * paintedPack.stepDegrees}°`;
        $("atlas").href = sprite.file;
        $("atlas").textContent = fixed ? "Mở sprite góc cố định" : "Mở bảng đủ 16 góc";
        $("model3d").hidden = !sprite.model3d;
        if (sprite.model3d) $("model3d").href = sprite.model3d;
        $("reference").hidden = fixed || !sprite.reference;
        if (sprite.reference) $("reference").href = sprite.reference;
    }

    function changeAngle(value) {
        if (sprites.get(entity.value).frameCount === 1) return;
        angle.value = (value % DIRECTIONS + DIRECTIONS) % DIRECTIONS;
        drawInspector();
    }

    function animate(now) {
        animationFrame = 0;
        if (playing) {
            if (previous) seconds = (seconds + Math.min(.05, (now - previous) / 1000)) % review.duration;
            previous = now;
            time.value = seconds;
        }
        drawMap(now);
        if (playing || currentShot) ensureAnimation();
    }

    function ensureAnimation() {
        if (!animationFrame) animationFrame = requestAnimationFrame(animate);
    }

    $("play").addEventListener("click", () => {
        playing = !playing;
        $("play").textContent = playing ? "Tạm dừng" : "Phát mô phỏng";
        $("play").setAttribute("aria-pressed", String(playing));
        previous = 0;
        if (playing) ensureAnimation();
    });
    fire.addEventListener("click", () => {
        const id = weapon.value;
        let scene = getScene(seconds), source = scene.find(item => item.id === id);
        let destination = fireTarget(id, scene, source, target.value);
        const inView = item => item.x >= 45 && item.x <= WIDTH - 45;
        if (!inView(source) || !inView(destination)) {
            seconds = Number(time.defaultValue);
            time.value = seconds;
            scene = getScene(seconds);
            source = scene.find(item => item.id === id);
            destination = fireTarget(id, scene, source, target.value);
        }
        const goal = impactPoint(id, destination);
        currentShot = {
            id, sourceIndex: source.index, spec: weaponPresentation[id], started: performance.now(), heading: aimAt(source, goal),
            origin: paintedShotOrigin(sprites, id, source, goal), goal, reachedTarget: false
        };
        ensureAnimation();
    });
    time.addEventListener("input", () => { seconds = Number(time.value); currentShot = null; drawMap(); });
    target.addEventListener("change", () => { currentShot = null; drawMap(); });
    vectors.addEventListener("input", () => drawMap());
    entity.addEventListener("change", drawInspector);
    angle.addEventListener("input", drawInspector);
    aimAngle.addEventListener("input", drawInspector);
    crewMarks.addEventListener("change", drawInspector);
    $("prev").addEventListener("click", () => changeAngle(Number(angle.value) - 1));
    $("next").addEventListener("click", () => changeAngle(Number(angle.value) + 1));
    stageCanvas.addEventListener("pointerdown", event => {
        if (sprites.get(entity.value).frameCount === 1) return;
        drag = { x: event.clientX, start: Number(angle.value) };
        stageCanvas.setPointerCapture(event.pointerId);
    });
    $("stage").addEventListener("pointermove", event => {
        if (drag) changeAngle(drag.start + Math.round((event.clientX - drag.x) / 10));
    });
    $("stage").addEventListener("lostpointercapture", () => { drag = null; });
    drawMap();
    drawInspector();
    for (const control of controls) control.disabled = false;
}

start().catch(error => {
    $("error").hidden = false;
    $("error").textContent = `Thiếu ảnh xem trước ${error.message}. Hãy giải nén cả thư mục rồi mở lại index.html.`;
});
