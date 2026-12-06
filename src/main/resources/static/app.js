'use strict';

const MAX_FORECAST_DAYS_AHEAD = 14;
const EARLIEST_DATE = '1940-01-01';

const state = {
    location: null, // { name, region, country, latitude, longitude }
    units: 'metric',
    saved: [],
    chart: null,
};

const $ = (id) => document.getElementById(id);
const els = {
    form: $('query'),
    input: $('location-input'),
    suggestions: $('suggestions'),
    geolocate: $('geolocate'),
    saveLocation: $('save-location'),
    saved: $('saved'),
    start: $('start'),
    end: $('end'),
    submit: $('submit'),
    error: $('error'),
    results: $('results'),
    empty: $('empty'),
    title: $('results-title'),
    sub: $('results-sub'),
    summary: $('summary'),
    days: $('days'),
    chart: $('chart'),
};

// ---------------------------------------------------------------- dates

function isoDate(d) {
    // Local calendar date; toISOString() would shift to UTC
    const pad = (n) => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

function addDays(date, days) {
    const d = new Date(date);
    d.setDate(d.getDate() + days);
    return d;
}

function parseIso(s) {
    const [y, m, d] = s.split('-').map(Number);
    return new Date(y, m - 1, d);
}

const dateFmt = new Intl.DateTimeFormat(undefined, { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric' });
const shortDateFmt = new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'short' });
const formatDate = (s) => dateFmt.format(parseIso(s));
const formatShortDate = (s) => shortDateFmt.format(parseIso(s));

function applyPreset(preset) {
    const today = new Date();
    let start;
    let end;
    switch (preset) {
        case 'past7': start = addDays(today, -7); end = addDays(today, -1); break;
        case 'past30': start = addDays(today, -30); end = addDays(today, -1); break;
        case 'next7': start = today; end = addDays(today, 6); break;
        case 'next14': start = today; end = addDays(today, 13); break;
        case 'month':
            start = new Date(today.getFullYear(), today.getMonth(), 1);
            end = new Date(today.getFullYear(), today.getMonth() + 1, 0);
            break;
        case 'lastYear': {
            // Shift the currently selected frame back by one year
            const s = els.start.value ? parseIso(els.start.value) : addDays(today, -6);
            const e = els.end.value ? parseIso(els.end.value) : today;
            start = new Date(s.getFullYear() - 1, s.getMonth(), s.getDate());
            end = new Date(e.getFullYear() - 1, e.getMonth(), e.getDate());
            break;
        }
        default: return;
    }
    const maxEnd = addDays(today, MAX_FORECAST_DAYS_AHEAD);
    if (end > maxEnd) end = maxEnd;
    els.start.value = isoDate(start);
    els.end.value = isoDate(end);
}

function setDateLimits() {
    const max = isoDate(addDays(new Date(), MAX_FORECAST_DAYS_AHEAD));
    for (const input of [els.start, els.end]) {
        input.min = EARLIEST_DATE;
        input.max = max;
    }
}

// ---------------------------------------------------------------- api

async function api(path, options = {}) {
    const response = await fetch(path, {
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        ...options,
    });
    if (response.status === 204) return null;
    const body = await response.json().catch(() => null);
    if (!response.ok) {
        throw new Error(body?.detail || body?.title || `Request failed (${response.status})`);
    }
    return body;
}

// ---------------------------------------------------------------- location search

let searchTimer;
let searchSeq = 0;
let activeSuggestion = -1;

function locationLabel(loc) {
    return [loc.name, loc.region, loc.country].filter(Boolean).join(', ');
}

function setLocation(loc) {
    state.location = loc;
    els.input.value = locationLabel(loc);
    hideSuggestions();
    updateSaveButton();
}

function hideSuggestions() {
    els.suggestions.hidden = true;
    els.suggestions.replaceChildren();
    activeSuggestion = -1;
}

function renderSuggestions(results) {
    els.suggestions.replaceChildren();
    if (!results.length) {
        const li = document.createElement('li');
        li.textContent = 'No places found';
        li.className = 'muted';
        els.suggestions.append(li);
    }
    results.forEach((loc) => {
        const li = document.createElement('li');
        li.textContent = loc.name + ' ';
        const small = document.createElement('small');
        small.textContent = [loc.region, loc.country].filter(Boolean).join(', ');
        li.append(small);
        li.addEventListener('mousedown', (e) => {
            e.preventDefault();
            setLocation(loc);
        });
        li._location = loc;
        els.suggestions.append(li);
    });
    els.suggestions.hidden = false;
}

els.input.addEventListener('input', () => {
    state.location = null;
    updateSaveButton();
    clearTimeout(searchTimer);
    const q = els.input.value.trim();
    if (q.length < 2) {
        hideSuggestions();
        return;
    }
    searchTimer = setTimeout(async () => {
        const seq = ++searchSeq;
        try {
            const results = await api(`/api/locations/search?q=${encodeURIComponent(q)}`);
            if (seq === searchSeq) renderSuggestions(results);
        } catch (e) {
            showError(e.message);
        }
    }, 250);
});

els.input.addEventListener('keydown', (e) => {
    const items = [...els.suggestions.querySelectorAll('li')].filter((li) => li._location);
    if (els.suggestions.hidden || !items.length) return;
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
        e.preventDefault();
        activeSuggestion = (activeSuggestion + (e.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length;
        items.forEach((li, i) => li.classList.toggle('active', i === activeSuggestion));
    } else if (e.key === 'Enter' && activeSuggestion >= 0) {
        e.preventDefault();
        setLocation(items[activeSuggestion]._location);
    } else if (e.key === 'Escape') {
        hideSuggestions();
    }
});

els.input.addEventListener('blur', () => setTimeout(hideSuggestions, 100));

els.geolocate.addEventListener('click', () => {
    if (!navigator.geolocation) {
        showError('Your browser does not support geolocation.');
        return;
    }
    els.geolocate.disabled = true;
    navigator.geolocation.getCurrentPosition(
        (pos) => {
            els.geolocate.disabled = false;
            setLocation({
                name: 'My location',
                region: `${pos.coords.latitude.toFixed(2)}, ${pos.coords.longitude.toFixed(2)}`,
                latitude: pos.coords.latitude,
                longitude: pos.coords.longitude,
            });
        },
        (err) => {
            els.geolocate.disabled = false;
            showError(`Could not get your location: ${err.message}`);
        },
        { timeout: 10000 },
    );
});

// ---------------------------------------------------------------- saved locations

function findSaved(loc) {
    if (!loc) return null;
    return state.saved.find((s) =>
        Math.abs(s.latitude - loc.latitude) < 1e-6 && Math.abs(s.longitude - loc.longitude) < 1e-6);
}

function updateSaveButton() {
    const saved = findSaved(state.location);
    els.saveLocation.disabled = !state.location || !!saved;
    els.saveLocation.textContent = saved ? '★' : '☆';
    els.saveLocation.title = saved ? 'Saved' : 'Save this location';
}

function renderSaved() {
    els.saved.replaceChildren();
    for (const loc of state.saved) {
        const chip = document.createElement('span');
        chip.className = 'chip';

        const pick = document.createElement('button');
        pick.type = 'button';
        pick.textContent = loc.name;
        pick.title = locationLabel(loc);
        pick.addEventListener('click', () => {
            setLocation(loc);
            if (els.start.value && els.end.value) loadWeather();
        });

        const remove = document.createElement('button');
        remove.type = 'button';
        remove.className = 'remove';
        remove.textContent = '×';
        remove.setAttribute('aria-label', `Remove ${loc.name}`);
        remove.addEventListener('click', async () => {
            try {
                await api(`/api/locations/saved/${encodeURIComponent(loc.id)}`, { method: 'DELETE' });
                await loadSaved();
            } catch (e) {
                showError(e.message);
            }
        });

        chip.append(pick, remove);
        els.saved.append(chip);
    }
    updateSaveButton();
}

async function loadSaved() {
    try {
        state.saved = await api('/api/locations/saved');
    } catch (e) {
        state.saved = [];
        console.warn('Could not load saved locations', e);
    }
    renderSaved();
}

els.saveLocation.addEventListener('click', async () => {
    const loc = state.location;
    if (!loc) return;
    try {
        await api('/api/locations/saved', {
            method: 'POST',
            body: JSON.stringify({
                name: loc.name,
                region: loc.region ?? null,
                country: loc.country ?? null,
                latitude: loc.latitude,
                longitude: loc.longitude,
            }),
        });
        await loadSaved();
    } catch (e) {
        showError(e.message);
    }
});

// ---------------------------------------------------------------- weather

function showError(message) {
    els.error.textContent = message;
    els.error.hidden = !message;
}

function fmt(value, unit, digits = 1) {
    if (value === null || value === undefined) return '–';
    return `${Number(value).toFixed(digits)}${unit ? ' ' + unit : ''}`;
}

function fmtTemp(value, unit) {
    if (value === null || value === undefined) return '–';
    return `${Number(value).toFixed(1)}${unit}`;
}

function timeOf(isoDateTime) {
    return isoDateTime ? isoDateTime.slice(11, 16) : '–';
}

function syncUrl() {
    const params = new URLSearchParams();
    if (state.location) {
        params.set('lat', state.location.latitude);
        params.set('lon', state.location.longitude);
        params.set('name', state.location.name);
        if (state.location.region) params.set('region', state.location.region);
        if (state.location.country) params.set('country', state.location.country);
    }
    if (els.start.value) params.set('start', els.start.value);
    if (els.end.value) params.set('end', els.end.value);
    params.set('units', state.units);
    history.replaceState(null, '', `?${params}`);
}

async function loadWeather() {
    showError('');
    if (!state.location) {
        showError('Please choose a location from the suggestions.');
        els.input.focus();
        return;
    }
    if (!els.start.value || !els.end.value) {
        showError('Please choose a start and end date.');
        return;
    }
    if (els.end.value < els.start.value) {
        showError('The end date must not be before the start date.');
        return;
    }

    const params = new URLSearchParams({
        lat: state.location.latitude,
        lon: state.location.longitude,
        start: els.start.value,
        end: els.end.value,
        units: state.units,
    });

    syncUrl();
    els.submit.disabled = true;
    els.submit.textContent = 'Loading…';
    els.results.classList.add('loading');
    try {
        const report = await api(`/api/weather?${params}`);
        renderReport(report);
    } catch (e) {
        showError(e.message);
    } finally {
        els.submit.disabled = false;
        els.submit.textContent = 'Show weather';
        els.results.classList.remove('loading');
    }
}

function card(label, value, detail) {
    const div = document.createElement('div');
    div.className = 'card';
    const l = document.createElement('div');
    l.className = 'label';
    l.textContent = label;
    const v = document.createElement('div');
    v.className = 'value';
    v.textContent = value;
    div.append(l, v);
    if (detail) {
        const d = document.createElement('div');
        d.className = 'detail';
        d.textContent = detail;
        div.append(d);
    }
    return div;
}

function renderReport(report) {
    const u = report.units;
    const s = report.summary;

    els.title.textContent = locationLabel(state.location);
    const sources = [];
    if (s.historicalDays) sources.push(`${s.historicalDays} observed`);
    if (s.forecastDays) sources.push(`${s.forecastDays} forecast`);
    els.sub.textContent = `${formatDate(report.startDate)} – ${formatDate(report.endDate)} · `
        + `${s.dayCount} day${s.dayCount === 1 ? '' : 's'} (${sources.join(', ') || 'no data'})`
        + (report.timezone ? ` · ${report.timezone}` : '');

    els.summary.replaceChildren(
        card('Average', fmtTemp(s.averageTemperature, u.temperature),
            s.mostCommonCondition ? `${s.mostCommonCondition.icon} mostly ${s.mostCommonCondition.description.toLowerCase()}` : ''),
        card('Highest', fmtTemp(s.highestTemperature?.value, u.temperature),
            s.highestTemperature ? formatShortDate(s.highestTemperature.date) : ''),
        card('Lowest', fmtTemp(s.lowestTemperature?.value, u.temperature),
            s.lowestTemperature ? formatShortDate(s.lowestTemperature.date) : ''),
        card('Precipitation', fmt(s.totalPrecipitation, u.precipitation, u.precipitation === 'in' ? 2 : 1),
            `${s.wetDays} wet day${s.wetDays === 1 ? '' : 's'}`),
        card('Strongest wind', fmt(s.strongestWind?.value, u.windSpeed, 0),
            s.strongestWind ? formatShortDate(s.strongestWind.date) : ''),
    );

    renderChart(report);
    renderTable(report);

    els.results.hidden = false;
    els.empty.hidden = true;
}

function renderTable(report) {
    const u = report.units;
    const rows = report.days.map((d) => {
        const tr = document.createElement('tr');
        const cells = [
            [formatDate(d.date), ''],
            [null, ''],
            [fmtTemp(d.temperatureMax, u.temperature), 'num hot'],
            [fmtTemp(d.temperatureMin, u.temperature), 'num cold'],
            [`${fmtTemp(d.apparentTemperatureMax, u.temperature)} / ${fmtTemp(d.apparentTemperatureMin, u.temperature)}`, 'num hide-sm'],
            [fmt(d.precipitationSum, u.precipitation, u.precipitation === 'in' ? 2 : 1), 'num'],
            [fmt(d.windSpeedMax, u.windSpeed, 0), 'num hide-sm'],
            [`↑ ${timeOf(d.sunrise)}  ↓ ${timeOf(d.sunset)}`, 'hide-sm'],
        ];
        cells.forEach(([text, cls], i) => {
            const td = document.createElement('td');
            if (cls) td.className = cls;
            if (i === 1) {
                const icon = document.createElement('span');
                icon.className = 'icon';
                icon.textContent = d.condition.icon;
                td.append(icon, d.condition.description);
            } else {
                td.textContent = text;
            }
            if (i === 0 && d.source === 'FORECAST') {
                const badge = document.createElement('span');
                badge.className = 'badge';
                badge.textContent = 'forecast';
                td.append(badge);
            }
            tr.append(td);
        });
        return tr;
    });
    els.days.replaceChildren(...rows);
}

function cssVar(name) {
    return getComputedStyle(document.documentElement).getPropertyValue(name).trim();
}

function renderChart(report) {
    if (!window.Chart) return; // CDN unavailable: the table still shows everything
    const u = report.units;
    const labels = report.days.map((d) => formatShortDate(d.date));
    const text = cssVar('--muted');
    const grid = cssVar('--border');

    if (state.chart) state.chart.destroy();
    state.chart = new Chart(els.chart, {
        data: {
            labels,
            datasets: [
                {
                    type: 'line',
                    label: `High (${u.temperature})`,
                    data: report.days.map((d) => d.temperatureMax),
                    borderColor: cssVar('--hot'),
                    backgroundColor: cssVar('--hot'),
                    tension: 0.3,
                    pointRadius: report.days.length > 60 ? 0 : 3,
                    yAxisID: 'temp',
                },
                {
                    type: 'line',
                    label: `Low (${u.temperature})`,
                    data: report.days.map((d) => d.temperatureMin),
                    borderColor: cssVar('--cold'),
                    backgroundColor: cssVar('--cold'),
                    tension: 0.3,
                    pointRadius: report.days.length > 60 ? 0 : 3,
                    yAxisID: 'temp',
                },
                {
                    type: 'bar',
                    label: `Precipitation (${u.precipitation})`,
                    data: report.days.map((d) => d.precipitationSum),
                    backgroundColor: cssVar('--rain') + '99',
                    borderRadius: 3,
                    yAxisID: 'precip',
                },
            ],
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            interaction: { mode: 'index', intersect: false },
            plugins: {
                legend: { labels: { color: text, usePointStyle: true } },
            },
            scales: {
                x: { ticks: { color: text, maxRotation: 0, autoSkipPadding: 12 }, grid: { display: false } },
                temp: {
                    position: 'left',
                    ticks: { color: text, callback: (v) => `${v}${u.temperature}` },
                    grid: { color: grid },
                },
                precip: {
                    position: 'right',
                    beginAtZero: true,
                    ticks: { color: text },
                    grid: { display: false },
                },
            },
        },
    });
}

// ---------------------------------------------------------------- wiring

document.querySelectorAll('[data-preset]').forEach((btn) =>
    btn.addEventListener('click', () => {
        applyPreset(btn.dataset.preset);
        if (state.location) loadWeather();
    }));

document.querySelectorAll('[data-units]').forEach((btn) =>
    btn.addEventListener('click', () => {
        state.units = btn.dataset.units;
        document.querySelectorAll('[data-units]').forEach((b) => b.classList.toggle('active', b === btn));
        if (!els.results.hidden) loadWeather();
    }));

els.form.addEventListener('submit', (e) => {
    e.preventDefault();
    loadWeather();
});

function restoreFromUrl() {
    const p = new URLSearchParams(location.search);
    if (p.get('units') === 'imperial') {
        state.units = 'imperial';
        document.querySelectorAll('[data-units]').forEach((b) =>
            b.classList.toggle('active', b.dataset.units === 'imperial'));
    }
    if (p.get('start')) els.start.value = p.get('start');
    if (p.get('end')) els.end.value = p.get('end');
    const lat = parseFloat(p.get('lat'));
    const lon = parseFloat(p.get('lon'));
    if (!Number.isNaN(lat) && !Number.isNaN(lon)) {
        setLocation({
            name: p.get('name') || `${lat.toFixed(2)}, ${lon.toFixed(2)}`,
            region: p.get('region'),
            country: p.get('country'),
            latitude: lat,
            longitude: lon,
        });
        return els.start.value && els.end.value;
    }
    return false;
}

setDateLimits();
applyPreset('past7');
loadSaved();
if (restoreFromUrl()) loadWeather();
