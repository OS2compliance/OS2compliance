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

function canAccessUrl(url) {
    const section = sectionForUrl(url);
    return section == null || userSections == null || userSections.has(section);
}

// Escapes text before it is put into the HTML strings built below. Not named escapeHtml, as other scripts define that globally.
function escapeForSectionLink(value) {
    if (value == null) {
        return '';
    }
    return String(value)
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;')
        .replaceAll("'", '&#39;');
}

/**
 * Builds a link when the user has access to the module the url belongs to, otherwise a disabled label.
 * `url` and `label` are plain text and are escaped here. `attributes` is trusted markup written by the caller
 * (e.g. 'class="x"'), so never pass user data in it.
 */
function sectionLink(url, label, attributes = '') {
    const safeLabel = escapeForSectionLink(label);
    if (canAccessUrl(url)) {
        return `<a href="${escapeForSectionLink(url)}" ${attributes}>${safeLabel}</a>`;
    }
    return `<span class="text-muted" title="Du har ikke adgang til dette modul" aria-disabled="true">${safeLabel}</span>`;
}

function gridSectionLink(url, label, attributes = '') {
    return gridjs.html(sectionLink(url, label, attributes));
}
