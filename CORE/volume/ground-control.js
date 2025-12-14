// Updated rover_control.js — adiciona suporte explícito ao estado STATUS_SLEEP (SLEEP)
// Mantém o resto da lógica igual ao ficheiro original, só foram adicionadas
// verificações e apresentação para o estado de sleep.

const API_URL = 'http://10.0.10.1:8080/api';
const UPDATE_INTERVAL = 1000;
const MAX_LOGS = 200;
const MAX_PATH_POINTS = 300;

// mapa: coordenadas em metros (mesmo espaço que a simulação usa)
const mapConfig = {
    width: 800,
    height: 320,

    // zoom e pan
    baseScale: 2.0,        // 1m = 2px na escala base
    zoom: 1.0,             // zoom atual (1.0 = normal)
    minZoom: 0.5,
    maxZoom: 4.0,
    offsetX: 0,            // pan em pixels
    offsetY: 0,

    // nave-mãe em (0,0)
    mothershipPosition: { x: 0, y: 0 },

    // Estes valores batem com Config.CHARGING_STATIONS
    // rover_control.js - substituir as linhas 25-29
chargers: [
    { id: 'BASE',      x: 0.0,    y: 0.0    },   // Base principal
    { id: 'NORDESTE',  x: 500.0,  y: 500.0  },   // Estação nordeste
    { id: 'NOROESTE',  x: -250.0, y: 300.0  },   // Estação noroeste
    { id: 'SUDESTE',   x: 200.0,  y: -200.0 }    // Estação sudeste
],
    

proximityRadius: 0.2  // Igualar ao Java
};

// Paleta de cores para trajetos dos rovers
const roverColors = [
    '#0ea5e9', // azul
    '#22c55e', // verde
    '#eab308', // amarelo
    '#f97316', // laranja
    '#ec4899', // rosa
    '#8b5cf6', // roxo
    '#14b8a6', // ciano
    '#f97373', // vermelho claro
];

function getRoverColor(roverId) {
    const idx = Math.abs(roverId) % roverColors.length;
    return roverColors[idx];
}

let logs = [];
let currentFilter = 'ALL';
let lastRoverStates = {};
let lastMissionStates = {};
let roverPaths = {}; // { roverId: [{x,y}, ...] }

let mapCanvas = null;
let mapCtx = null;

// estado de pan com rato
let isPanning = false;
let panStartX = 0;
let panStartY = 0;
let panStartOffsetX = 0;
let panStartOffsetY = 0;

function addLog(level, message, source = 'SYSTEM') {
    const timestamp = new Date().toLocaleTimeString('en-US', { hour12: false });
    logs.unshift({ timestamp, level, message, source });

    if (logs.length > MAX_LOGS) {
        logs = logs.slice(0, MAX_LOGS);
    }

    renderLogs();
}

function renderLogs() {
    const container = document.getElementById('logs-container');
    let filtered = logs;

    if (currentFilter !== 'ALL') {
        if (['ROVER', 'MOTHERSHIP', 'MISSION', 'SYSTEM'].includes(currentFilter)) {
            filtered = logs.filter(log => log.source === currentFilter);
        } else {
            filtered = logs.filter(log => log.level === currentFilter);
        }
    }

    if (filtered.length === 0) {
        container.innerHTML = `
            <div class="log-entry SYSTEM">
                <span class="log-timestamp">--:--:--</span>
                <span class="log-level">SYSTEM</span>
                <span class="log-source">CORE</span>
                <span class="log-message">No logs to display</span>
            </div>
        `;
        return;
    }

    container.innerHTML = filtered.map(log => `
        <div class="log-entry ${log.level}">
            <span class="log-timestamp">${log.timestamp}</span>
            <span class="log-level">${log.level}</span>
            <span class="log-source">${log.source}</span>
            <span class="log-message">${log.message}</span>
        </div>
    `).join('');
}

function clearLogs() {
    logs = [];
    addLog('SYSTEM', 'Logs cleared', 'SYSTEM');
}

// Log filters + mapa
document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('.log-filter').forEach(btn => {
        btn.addEventListener('click', (e) => {
            document.querySelectorAll('.log-filter').forEach(b => b.classList.remove('active'));
            e.target.classList.add('active');
            currentFilter = e.target.dataset.filter;
            renderLogs();
        });
    });

    mapCanvas = document.getElementById('mission-map');
    if (mapCanvas) {
        const container = document.getElementById('map-container');
        mapCanvas.width = container.clientWidth;
        mapCanvas.height = container.clientHeight;
        mapConfig.width = mapCanvas.width;
        mapConfig.height = mapCanvas.height;
        mapCtx = mapCanvas.getContext('2d');

        // centro inicial
        mapConfig.offsetX = 0;
        mapConfig.offsetY = 0;

        // eventos de pan / zoom
        initMapInteractions();
    }
});

function initMapInteractions() {
    if (!mapCanvas) return;

    // pan com rato (drag)
    mapCanvas.addEventListener('mousedown', (e) => {
        isPanning = true;
        panStartX = e.clientX;
        panStartY = e.clientY;
        panStartOffsetX = mapConfig.offsetX;
        panStartOffsetY = mapConfig.offsetY;
    });

    window.addEventListener('mousemove', (e) => {
        if (!isPanning) return;
        const dx = e.clientX - panStartX;
        const dy = e.clientY - panStartY;
        mapConfig.offsetX = panStartOffsetX + dx;
        mapConfig.offsetY = panStartOffsetY + dy;
        // redesenha
        // drawMap será chamado a cada updateAll, mas ao pan é bom redesenhar já:
        requestAnimationFrame(() => drawMap(lastKnownRoverData));
    });

    window.addEventListener('mouseup', () => {
        isPanning = false;
    });

    // zoom com roda do rato
    mapCanvas.addEventListener('wheel', (e) => {
        e.preventDefault();

        const delta = Math.sign(e.deltaY); // -1 para up (zoom in), 1 para down (zoom out)
        const oldZoom = mapConfig.zoom;
        let newZoom = oldZoom;

        const zoomFactor = 0.1;
        if (delta > 0) {
            newZoom = Math.max(mapConfig.minZoom, oldZoom - zoomFactor);
        } else if (delta < 0) {
            newZoom = Math.min(mapConfig.maxZoom, oldZoom + zoomFactor);
        }

        if (newZoom === oldZoom) return;

        // zoom em torno da posição do rato (para sensação melhor)
        const rect = mapCanvas.getBoundingClientRect();
        const mouseX = e.clientX - rect.left;
        const mouseY = e.clientY - rect.top;

        const scaleChange = newZoom / oldZoom;

        // ajusta offset para manter ponto de foco sob o rato
        mapConfig.offsetX = mouseX - (mouseX - mapConfig.offsetX) * scaleChange;
        mapConfig.offsetY = mouseY - (mouseY - mapConfig.offsetY) * scaleChange;

        mapConfig.zoom = newZoom;

        requestAnimationFrame(() => drawMap(lastKnownRoverData));
    }, { passive: false });
}

async function fetchData(endpoint) {
    const response = await fetch(`${API_URL}${endpoint}`);
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    return await response.json();
}

function updateTime() {
    const now = new Date();
    document.getElementById('current-time').textContent =
        now.toLocaleTimeString('en-US', { hour12: false });
}

function updateStats(data) {
    document.getElementById('stat-total').textContent = data.stats.total;
    document.getElementById('stat-rovers').textContent = new Set(
        data.missions.filter(m => m.roverId !== null).map(m => m.roverId)
    ).size;
    document.getElementById('stat-progress').textContent = data.stats.inProgress;
    document.getElementById('stat-completed').textContent = data.stats.completed;
}

function getBatteryClass(battery) {
    if (battery > 60) return 'high';
    if (battery > 30) return 'medium';
    return 'low';
}

// status unificado: usar SEMPRE telemetry.status
function getRoverStatus(rover, telemetry, mission) {
    const statusCode = telemetry && telemetry.status ? telemetry.status : 'STATUS_UNKNOWN';
    const short = statusCode.replace('STATUS_', '');

    if (statusCode === 'STATUS_TRAVELING') {
        return { badge: 'badge-traveling', text: 'TRAVELING', raw: statusCode };
    }
    if (statusCode === 'STATUS_BUSY') {
        return { badge: 'badge-busy', text: 'BUSY', raw: statusCode };
    }
    if (statusCode === 'STATUS_SLEEP') {
        return { badge: 'badge-sleep', text: 'SLEEP', raw: statusCode }; // novo estado SLEEP
    }
    if (statusCode === 'STATUS_READY') {
        if (mission) {
            return { badge: 'badge-waiting', text: 'ASSIGNED', raw: statusCode };
        }
        if (rover.waiting) {
            return { badge: 'badge-waiting', text: 'WAITING', raw: statusCode };
        }
        return { badge: 'badge-ready', text: 'READY', raw: statusCode };
    }

    // fallback
    if (rover.waiting) {
        return { badge: 'badge-waiting', text: 'WAITING', raw: statusCode };
    }
    return { badge: 'badge-ready', text: short, raw: statusCode };
}

function registerRoverPosition(roverId, telemetry) {
    if (!telemetry || !telemetry.position) return;
    if (!roverPaths[roverId]) roverPaths[roverId] = [];

    roverPaths[roverId].push({ x: telemetry.position.x, y: telemetry.position.y });

    if (roverPaths[roverId].length > MAX_PATH_POINTS) {
        roverPaths[roverId].shift();
    }
}

function worldToCanvas(pos) {
    const cx = mapConfig.width / 2;
    const cy = mapConfig.height / 2;

    const scale = mapConfig.baseScale * mapConfig.zoom;

    return {
        x: cx + pos.x * scale + mapConfig.offsetX,
        y: cy - pos.y * scale + mapConfig.offsetY
    };
}

function distance(a, b) {
    const dx = a.x - b.x;
    const dy = a.y - b.y;
    return Math.sqrt(dx * dx + dy * dy);
}

function isNearAnyCharger(position) {
    if (!position) return false;
    return mapConfig.chargers.some(ch => {
        const d = distance(position, ch);
        return d <= mapConfig.proximityRadius;
    });
}

// última posição de rovers para redibujar durante pan/zoom
let lastKnownRoverData = { rovers: [] };

function drawMap(roversData) {
    if (!mapCtx || !mapCanvas) return;

    // guardar para redibujar durante pan/zoom
    if (roversData && roversData.rovers) {
        lastKnownRoverData = roversData;
    }

    mapCtx.clearRect(0, 0, mapCanvas.width, mapCanvas.height);

    // fundo: grelha suave (em espaço de ecrã mesmo, não mundo)
    mapCtx.strokeStyle = 'rgba(148, 163, 184, 0.12)';
    mapCtx.lineWidth = 1;
    const step = 40;
    for (let x = 0; x < mapCanvas.width; x += step) {
        mapCtx.beginPath();
        mapCtx.moveTo(x, 0);
        mapCtx.lineTo(x, mapCanvas.height);
        mapCtx.stroke();
    }
    for (let y = 0; y < mapCanvas.height; y += step) {
        mapCtx.beginPath();
        mapCtx.moveTo(0, y);
        mapCtx.lineTo(mapCanvas.width, y);
        mapCtx.stroke();
    }

    // nave-mãe (0,0)
    const mothershipCanvasPos = worldToCanvas(mapConfig.mothershipPosition);
    mapCtx.fillStyle = '#10b981';
    mapCtx.beginPath();
    mapCtx.arc(mothershipCanvasPos.x, mothershipCanvasPos.y, 7, 0, Math.PI * 2);
    mapCtx.fill();

    // estações de carregamento
    mapCtx.save();
    mapConfig.chargers.forEach(ch => {
        const p = worldToCanvas({ x: ch.x, y: ch.y });

        // raio de proximidade visual
        const radiusWorld = mapConfig.proximityRadius;
        const edgeWorld = { x: ch.x + radiusWorld, y: ch.y };
        const pEdge = worldToCanvas(edgeWorld);
        const radiusPx = Math.abs(pEdge.x - p.x);

        mapCtx.beginPath();
        mapCtx.fillStyle = 'rgba(245, 158, 11, 0.10)';
        mapCtx.strokeStyle = 'rgba(245, 158, 11, 0.40)';
        mapCtx.lineWidth = 1;
        mapCtx.arc(p.x, p.y, radiusPx, 0, Math.PI * 2);
        mapCtx.fill();
        mapCtx.stroke();

        // quadrado da estação
        mapCtx.fillStyle = '#f59e0b';
        mapCtx.beginPath();
        mapCtx.rect(p.x - 4, p.y - 4, 8, 8);
        mapCtx.fill();
    });
    mapCtx.restore();

    // paths + rovers
    if (lastKnownRoverData && lastKnownRoverData.rovers) {
        lastKnownRoverData.rovers.forEach(rover => {
            const path = roverPaths[rover.id] || [];
            const color = getRoverColor(rover.id);

            if (path.length > 1) {
                mapCtx.strokeStyle = color;
                mapCtx.lineWidth = 2;
                mapCtx.beginPath();
                const first = worldToCanvas(path[0]);
                mapCtx.moveTo(first.x, first.y);
                for (let i = 1; i < path.length; i++) {
                    const p = worldToCanvas(path[i]);
                    mapCtx.lineTo(p.x, p.y);
                }
                mapCtx.stroke();
            }

            const telemetry = rover.telemetry;
            if (telemetry && telemetry.position) {
                const worldPos = telemetry.position;
                const p = worldToCanvas(worldPos);
                const nearCharger = isNearAnyCharger(worldPos);

                // se estiver em SLEEP, usar cor apagada no mapa
                const isSleep = telemetry.status === 'STATUS_SLEEP';
                if (nearCharger && !isSleep) {
                    mapCtx.save();
                    mapCtx.shadowColor = color;
                    mapCtx.shadowBlur = 18;
                    mapCtx.fillStyle = color;
                    mapCtx.beginPath();
                    mapCtx.arc(p.x, p.y, 6, 0, Math.PI * 2);
                    mapCtx.fill();
                    mapCtx.restore();
                }

                mapCtx.fillStyle = isSleep ? '#64748b' : color;
                mapCtx.beginPath();
                mapCtx.arc(p.x, p.y, isSleep ? 4 : 5, 0, Math.PI * 2);
                mapCtx.fill();
            }
        });
    }
}

function updateRovers(roversData, missionsData) {
    const container = document.getElementById('rovers-container');

    if (!roversData.rovers || roversData.rovers.length === 0) {
        container.innerHTML = '<div class="loading">No rovers registered</div>';
        return;
    }

    roversData.rovers.forEach(rover => {
        const mission = missionsData.missions.find(m =>
            m.roverId === rover.id && (m.status === 'ASSIGNED' || m.status === 'IN_PROGRESS')
        );

        const telemetry = rover.telemetry;
        const status = getRoverStatus(rover, telemetry, mission);
        const lastState = lastRoverStates[rover.id];

        if (!lastState) {
            addLog('INFO', `ROVER #${rover.id} connected`, 'ROVER');
            addLog(
                'INFO',
                `ROVER #${rover.id} capabilities: ${rover.capabilities.map(c => c.replace('CAP_', '')).join(', ')}`,
                'ROVER'
            );
        } else {
            if (lastState.rawStatus !== status.raw) {
                const prev = lastState.rawStatus ? lastState.rawStatus.replace('STATUS_', '') : 'UNKNOWN';
                const curr = status.raw ? status.raw.replace('STATUS_', '') : 'UNKNOWN';
                let lvl = 'INFO';
                if (status.text === 'BUSY' || status.text === 'TRAVELING') lvl = 'INFO';
                if (status.text === 'READY' || status.text === 'WAITING' || status.text === 'ASSIGNED') lvl = 'SUCCESS';
                if (status.text === 'SLEEP') lvl = 'INFO';
                addLog(
                    lvl,
                    `ROVER #${rover.id} physical status: ${prev} → ${curr}`,
                    'ROVER'
                );
            }

            if (lastState.displayStatus !== status.text) {
                let lvl = 'INFO';
                if (status.text === 'BUSY' || status.text === 'TRAVELING') lvl = 'INFO';
                if (status.text === 'READY') lvl = 'SUCCESS';
                if (status.text === 'WAITING' || status.text === 'ASSIGNED') lvl = 'INFO';
                if (status.text === 'SLEEP') lvl = 'INFO';
                addLog(
                    lvl,
                    `ROVER #${rover.id} operational status: ${lastState.displayStatus} → ${status.text}`,
                    'ROVER'
                );
            }

            if (telemetry && typeof lastState.battery === 'number') {
                if (telemetry.battery < 20 && lastState.battery >= 20) {
                    addLog(
                        'ERROR',
                        `ROVER #${rover.id} critical battery: ${telemetry.battery.toFixed(1)}% - immediate recharge required`,
                        'ROVER'
                    );
                } else if (telemetry.battery < 40 && lastState.battery >= 40) {
                    addLog(
                        'WARNING',
                        `ROVER #${rover.id} low battery: ${telemetry.battery.toFixed(1)}% - consider recharging`,
                        'ROVER'
                    );
                } else if (telemetry.battery > 90 && lastState.battery <= 90) {
                    addLog(
                        'SUCCESS',
                        `ROVER #${rover.id} battery charged: ${telemetry.battery.toFixed(1)}%`,
                        'ROVER'
                    );
                }
            }

            if (telemetry && lastState.position) {
                const dx = telemetry.position.x - lastState.position.x;
                const dy = telemetry.position.y - lastState.position.y;
                const distanceMoved = Math.sqrt(dx * dx + dy * dy);
                if (distanceMoved > 5) {
                    addLog(
                        'INFO',
                        `ROVER #${rover.id} moved to (${telemetry.position.x.toFixed(1)}, ${telemetry.position.y.toFixed(1)}) - Δ=${distanceMoved.toFixed(1)}m`,
                        'ROVER'
                    );
                }
            }

            if (telemetry && typeof lastState.speed === 'number') {
                if (telemetry.speed > 0 && lastState.speed === 0) {
                    addLog(
                        'INFO',
                        `ROVER #${rover.id} started moving at ${telemetry.speed.toFixed(2)} m/s`,
                        'ROVER'
                    );
                } else if (telemetry.speed === 0 && lastState.speed > 0) {
                    addLog('INFO', `ROVER #${rover.id} stopped`, 'ROVER');
                }
            }

            if (!lastState.missionId && mission) {
                addLog(
                    'INFO',
                    `ROVER #${rover.id} assigned to Mission #${mission.id} - ${mission.task.replace('TASK_', '').replace(/_/g, ' ')}`,
                    'ROVER'
                );
            } else if (lastState.missionId && !mission) {
                addLog(
                    'SUCCESS',
                    `ROVER #${rover.id} mission #${lastState.missionId} completed - rover available`,
                    'ROVER'
                );
            }

            if (telemetry && typeof lastState.temperature === 'number') {
                if (telemetry.temperature > 60 && lastState.temperature <= 60) {
                    addLog(
                        'WARNING',
                        `ROVER #${rover.id} high temperature: ${telemetry.temperature.toFixed(1)}°C`,
                        'ROVER'
                    );
                } else if (telemetry.temperature < -40 && lastState.temperature >= -40) {
                    addLog(
                        'WARNING',
                        `ROVER #${rover.id} low temperature: ${telemetry.temperature.toFixed(1)}°C`,
                        'ROVER'
                    );
                }
            }
        }

        lastRoverStates[rover.id] = {
            displayStatus: status.text,
            rawStatus: status.raw,
            battery: telemetry ? telemetry.battery : 0,
            missionId: mission ? mission.id : null,
            position: telemetry && telemetry.position ? { ...telemetry.position } : null,
            speed: telemetry ? telemetry.speed : 0,
            temperature: telemetry ? telemetry.temperature : 0
        };

        if (telemetry && telemetry.position) {
            registerRoverPosition(rover.id, telemetry);
        }
    });

    const containerHtml = roversData.rovers.map(rover => {
        const mission = missionsData.missions.find(m =>
            m.roverId === rover.id && (m.status === 'ASSIGNED' || m.status === 'IN_PROGRESS')
        );

        const telemetry = rover.telemetry || {
            battery: 0, temperature: 0, speed: 0, distanceTraveled: 0,
            consumption: 0, pressure: 0, radiation: 0,
            position: { x: 0, y: 0 }, uptime: 0, status: null
        };

        const status = getRoverStatus(rover, telemetry, mission);
        const statusBadge = `<span class="badge ${status.badge}">${status.text}</span>`;

        const noData = !rover.telemetry;
        const telemetryDisplay = noData
            ? '<div style="text-align: center; padding: 2rem; color: var(--text-secondary);">No telemetry data available</div>'
            : `
                <div class="telemetry-grid">
                    <div class="telemetry-item">
                        <div class="telemetry-label">Battery</div>
                        <div class="telemetry-value">
                            <div class="battery-indicator">
                                <div class="battery-bar">
                                    <div class="battery-fill ${getBatteryClass(telemetry.battery)}" 
                                         style="width: ${telemetry.battery}%"></div>
                                </div>
                                ${telemetry.battery.toFixed(1)}%
                            </div>
                        </div>
                    </div>
                    <div class="telemetry-item">
                        <div class="telemetry-label">Status</div>
                        <div class="telemetry-value" style="font-size: 0.875rem;">
                            ${telemetry.status ? telemetry.status.replace('STATUS_', '') : 'UNKNOWN'}
                        </div>
                    </div>
                    <div class="telemetry-item">
                        <div class="telemetry-label">Temperature</div>
                        <div class="telemetry-value">${telemetry.temperature.toFixed(1)}<span class="telemetry-unit">°C</span></div>
                    </div>
                    <div class="telemetry-item">
                        <div class="telemetry-label">Speed</div>
                        <div class="telemetry-value">${telemetry.speed.toFixed(2)}<span class="telemetry-unit">m/s</span></div>
                    </div>
                    <div class="telemetry-item">
                        <div class="telemetry-label">Position</div>
                        <div class="telemetry-value">(${telemetry.position.x.toFixed(1)}, ${telemetry.position.y.toFixed(1)})</div>
                    </div>
                    <div class="telemetry-item">
                        <div class="telemetry-label">Distance</div>
                        <div class="telemetry-value">${telemetry.distanceTraveled.toFixed(2)}<span class="telemetry-unit">km</span></div>
                    </div>
                    <div class="telemetry-item">
                        <div class="telemetry-label">Consumption</div>
                        <div class="telemetry-value">${telemetry.consumption.toFixed(1)}<span class="telemetry-unit">W</span></div>
                    </div>
                    <div class="telemetry-item">
                        <div class="telemetry-label">Pressure</div>
                        <div class="telemetry-value">${telemetry.pressure.toFixed(2)}<span class="telemetry-unit">kPa</span></div>
                    </div>
                    <div class="telemetry-item">
                        <div class="telemetry-label">Radiation</div>
                        <div class="telemetry-value">${telemetry.radiation.toFixed(3)}<span class="telemetry-unit">mSv/h</span></div>
                    </div>
                    <div class="telemetry-item">
                        <div class="telemetry-label">Uptime</div>
                        <div class="telemetry-value">${telemetry.uptime}<span class="telemetry-unit">s</span></div>
                    </div>
                </div>
            `;

        return `
            <div class="rover-card">
                <div class="rover-header">
                    <div class="rover-id">ROVER #${rover.id}</div>
                    <div class="rover-status">${statusBadge}</div>
                </div>
                <div class="capabilities">
                    ${rover.capabilities.map(cap =>
                        `<span class="capability-badge">${cap.replace('CAP_', '').replace(/_/g, ' ')}</span>`
                    ).join('')}
                </div>
                ${telemetryDisplay}
                ${mission ? `
                    <div style="margin-top: 1rem; padding-top: 1rem; border-top: 1px solid var(--border);">
                        <div style="font-size: 0.875rem; color: var(--text-secondary);">
                            Current Mission: <strong>#${mission.id} - ${mission.task.replace('TASK_', '').replace(/_/g, ' ')}</strong>
                        </div>
                    </div>
                ` : ''}
            </div>
        `;
    }).join('');

    container.innerHTML = containerHtml;

    drawMap(roversData);
}

function updateMissions(data) {
    const container = document.getElementById('missions-container');

    if (!data.missions || data.missions.length === 0) {
        container.innerHTML = '<div class="loading">No missions available</div>';
        return;
    }

    data.missions.forEach(mission => {
        const lastState = lastMissionStates[mission.id];

        if (!lastState) {
            addLog(
                'SYSTEM',
                `Mission #${mission.id} created: ${mission.task.replace('TASK_', '').replace(/_/g, ' ')}`,
                'MISSION'
            );
        } else {
            if (lastState.status !== mission.status) {
                if (mission.status === 'IN_PROGRESS') {
                    addLog(
                        'INFO',
                        `Mission #${mission.id} started by Rover #${mission.roverId}`,
                        'MISSION'
                    );
                } else if (mission.status === 'COMPLETED') {
                    addLog(
                        'SUCCESS',
                        `Mission #${mission.id} completed successfully`,
                        'MISSION'
                    );
                } else if (mission.status === 'FAILED') {
                    addLog(
                        'ERROR',
                        `Mission #${mission.id} failed`,
                        'MISSION'
                    );
                } else if (mission.status === 'ASSIGNED') {
                    addLog(
                        'INFO',
                        `Mission #${mission.id} assigned to Rover #${mission.roverId}`,
                        'MISSION'
                    );
                }
            }

            if (mission.status === 'IN_PROGRESS' &&
                lastState.progress !== mission.progress) {
                if ([25, 50, 75].includes(mission.progress)) {
                    addLog(
                        'INFO',
                        `Mission #${mission.id} progress: ${mission.progress}%`,
                        'MISSION'
                    );
                }
            }
        }

        lastMissionStates[mission.id] = {
            status: mission.status,
            progress: mission.progress
        };
    });

    const sortedMissions = [...data.missions].sort((a, b) => {
        const order = { 'IN_PROGRESS': 0, 'ASSIGNED': 1, 'PENDING': 2, 'COMPLETED': 3, 'FAILED': 4 };
        return (order[a.status] || 99) - (order[b.status] || 99);
    });

    container.innerHTML = sortedMissions.map(mission => {
        const progressBar = mission.status === 'IN_PROGRESS' || mission.status === 'COMPLETED' ? `
            <div class="progress-container">
                <div class="progress-bar">
                    <div class="progress-fill" style="width: ${mission.progress}%"></div>
                </div>
                <div class="progress-text">${mission.progress}%</div>
            </div>
        ` : '';

        const summaryInfo = mission.currentSummary && mission.currentSummary.trim() !== ''
            ? `<div class="mission-summary">${mission.currentSummary}</div>`
            : '';

        return `
            <div class="mission-card">
                <div class="mission-header">
                    <div class="mission-id">MISSION #${mission.id}</div>
                    <span class="mission-status ${mission.status}">${mission.status.replace('_', ' ')}</span>
                </div>
                <div class="mission-details">
                    <div><strong>${mission.task.replace('TASK_', '').replace(/_/g, ' ')}</strong></div>
                    <div>Priority: ${mission.priority} | Duration: ${mission.duration}s</div>
                    ${mission.roverId !== null ? `<div>Rover: #${mission.roverId}</div>` : ''}
                    ${mission.elapsed ? `<div>Elapsed: ${mission.elapsed}s</div>` : ''}
                </div>
                ${summaryInfo}
                ${progressBar}
            </div>
        `;
    }).join('');
}

function showError(message) {
    document.getElementById('error-container').innerHTML = `
        <div class="error-banner"><strong>Connection Error:</strong> ${message}</div>
    `;
    addLog('ERROR', `API connection failed: ${message}`, 'MOTHERSHIP');
    const topStatus = document.getElementById('mothership-status');
    if (topStatus) {
        topStatus.querySelector('.status-dot').style.background = 'var(--danger)';
        topStatus.querySelector('span').textContent = 'CONNECTION LOST';
    }
}

function clearError() {
    document.getElementById('error-container').innerHTML = '';
    const topStatus = document.getElementById('mothership-status');
    if (topStatus) {
        topStatus.querySelector('.status-dot').style.background = 'var(--success)';
        topStatus.querySelector('span').textContent = 'SYSTEMS OPERATIONAL';
    }
}

async function updateAll() {
    try {
        const [status, rovers, missions] = await Promise.all([
            fetchData('/status'),
            fetchData('/rovers'),
            fetchData('/missions')
        ]);

        updateStats(status);
        updateRovers(rovers, missions);
        updateMissions(missions);
        clearError();
    } catch (error) {
        showError('Failed to connect to API server. Ensure it is running on port 8080.');
        console.error('API Error:', error);
    }
}

// Inicialização
addLog('SYSTEM', 'Ground Control System Online', 'SYSTEM');
addLog('INFO', 'Connecting to observation API...', 'MOTHERSHIP');

updateTime();
setInterval(updateTime, 1000);
updateAll();
setInterval(updateAll, UPDATE_INTERVAL);

console.log('Ground Control System Online');
console.log('Mission Control Active - Monitoring all rover operations');