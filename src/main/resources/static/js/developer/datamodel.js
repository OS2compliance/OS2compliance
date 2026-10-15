const ENTITIES_URL = '/rest/admin/developer/datamodel/entities';
const DIAGRAM_URL = '/rest/admin/developer/datamodel/er-diagram';

let entitySelect;
let depthSelect;
let columnsCheckbox;
let container;
let message;
let currentMermaid = '';
let renderCounter = 0;

document.addEventListener('DOMContentLoaded', () => {
    init();
});

async function init() {
    entitySelect = document.getElementById('entitySelect');
    depthSelect = document.getElementById('depthSelect');
    columnsCheckbox = document.getElementById('columnsCheckbox');
    container = document.getElementById('diagramContainer');
    message = document.getElementById('diagramMessage');

    mermaid.initialize({
        startOnLoad: false,
        maxTextSize: 200000,
        er: { useMaxWidth: false }
    });

    await loadEntities();
    bindEvents();
    await showDiagram();
}

async function loadEntities() {
    const response = await fetch(ENTITIES_URL);
    if (!response.ok) {
        showMessage('Kunne ikke hente listen over entiteter.');
        return;
    }
    const names = await response.json();
    entitySelect.add(new Option('Hele modellen', ''));
    names.forEach((name) => {
        entitySelect.add(new Option(name, name));
    });

    const requested = new URLSearchParams(window.location.search).get('entity');
    if (requested && names.includes(requested)) {
        entitySelect.value = requested;
    }
}

function bindEvents() {
    entitySelect.addEventListener('change', showDiagram);
    depthSelect.addEventListener('change', showDiagram);
    columnsCheckbox.addEventListener('change', showDiagram);

    document.getElementById('downloadMermaidButton').addEventListener('click', () => {
        download(`${fileBaseName()}.mmd`, currentMermaid, 'text/plain');
    });
    document.getElementById('downloadSvgButton').addEventListener('click', () => {
        const svg = container.querySelector('svg');
        if (svg) {
            download(`${fileBaseName()}.svg`, new XMLSerializer().serializeToString(svg), 'image/svg+xml');
        }
    });
}

async function showDiagram() {
    const entity = entitySelect.value;
    const wholeModel = entity === '';

    // The whole model with columns is unreadable and exceeds Mermaid's text size limit
    columnsCheckbox.disabled = wholeModel;
    depthSelect.disabled = wholeModel;

    const params = new URLSearchParams({
        depth: depthSelect.value,
        columns: String(!wholeModel && columnsCheckbox.checked)
    });
    if (!wholeModel) {
        params.set('entity', entity);
    }

    const response = await fetch(`${DIAGRAM_URL}?${params}`);
    if (!response.ok) {
        showMessage('Kunne ikke hente diagrammet.');
        return;
    }
    currentMermaid = await response.text();
    await draw(currentMermaid);
}

async function draw(definition) {
    const id = `erDiagram${renderCounter++}`;
    try {
        const { svg } = await mermaid.render(id, definition);
        container.innerHTML = svg;
        container.scrollTo(0, 0);
        showMessage('');
    } catch (error) {
        // Mermaid leaves its temporary element in the body when parsing fails
        document.getElementById(`d${id}`)?.remove();
        showMessage('Diagrammet kunne ikke tegnes.');
        console.error(error);
    }
}

function fileBaseName() {
    return `os2compliance-er-${entitySelect.value || 'hele-modellen'}`;
}

function download(filename, content, type) {
    const url = URL.createObjectURL(new Blob([content], { type }));
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    link.click();
    URL.revokeObjectURL(url);
}

function showMessage(text) {
    message.textContent = text;
}