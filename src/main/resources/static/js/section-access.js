/**
 * Adgangsstyring af links på tværs af moduler.
 *
 * En bruger kan have adgang til en side (fx Tilsyn i DBS) uden at have adgang til modulet et link i siden peger på
 * (fx Aktiver). Brug sectionLink() i stedet for at bygge <a href> i grids, så linket bliver slået fra når modulet mangler.
 *
 * Reglerne her skal følge @RequireXxx-annotationerne på controllerne (se SectionAccessInterceptor).
 */
const SECTION_BY_URL_PREFIX = [
    ['/dbs', 'ROLE_s_dbs'],
    ['/standards', 'ROLE_s_standard'],
    ['/registers', 'ROLE_s_register'],
    ['/kle', 'ROLE_s_register'],
    ['/assets/measures/schema', 'ROLE_s_configuration'],
    ['/assets', 'ROLE_s_asset'],
    ['/suppliers', 'ROLE_s_supplier'],
    ['/risks', 'ROLE_s_risk'],
    ['/dpia', 'ROLE_s_dpia'],
    ['/documents', 'ROLE_s_document'],
    ['/tasks', 'ROLE_s_task'],
    ['/incidents', 'ROLE_s_incident'],
    ['/reports', 'ROLE_s_report'],
    ['/precautions', 'ROLE_s_configuration'],
    ['/catalogs', 'ROLE_s_configuration'],
    ['/contacts', 'ROLE_s_configuration'],
    ['/settings', 'ROLE_s_settings'],
    ['/admin', 'ROLE_s_admin'],
    ['/developer', 'ROLE_s_admin'],
];

const userSections = (() => {
    const content = document.querySelector('meta[name="user-sections"]')?.content;
    return content == null ? null : new Set(content.split(',').map(s => s.trim()).filter(Boolean));
})();

function sectionForUrl(url) {
    const raw = String(url ?? '');
    const path = raw.startsWith(window.location.origin) ? raw.substring(window.location.origin.length) : raw;
    if (!path.startsWith('/')) {
        return null;
    }
    return SECTION_BY_URL_PREFIX.find(([prefix]) => path === prefix || path.startsWith(prefix + '/') || path.startsWith(prefix + '?'))?.[1] ?? null;
}

/** Sandt hvis brugeren må åbne siden. Ukendte URL'er og manglende rolleinfo giver adgang (serveren håndhæver stadig). */
function canAccessUrl(url) {
    const section = sectionForUrl(url);
    return section == null || userSections == null || userSections.has(section);
}

function escapeHtmlText(value) {
    const span = document.createElement('span');
    span.textContent = value ?? '';
    return span.innerHTML;
}

/**
 * Returnerer HTML for et link, eller en deaktiveret tekst hvis brugeren ikke har adgang til målsiden.
 * @param url målsiden
 * @param labelHtml linkets indhold (HTML, som det er)
 * @param attributes ekstra attributter på <a>, fx 'target="_blank"'. Ignoreres når linket er slået fra
 */
function sectionLink(url, labelHtml, attributes = '') {
    if (canAccessUrl(url)) {
        return `<a href="${url}" ${attributes}>${labelHtml}</a>`;
    }
    return `<span class="text-muted" title="Du har ikke adgang til dette modul" aria-disabled="true">${labelHtml}</span>`;
}

/** Som sectionLink, men som gridjs-celle. */
function gridSectionLink(url, labelHtml, attributes = '') {
    return gridjs.html(sectionLink(url, labelHtml, attributes));
}
