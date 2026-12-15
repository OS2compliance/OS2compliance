export function maintainedTitle(systemName) {
    return `Vedligeholdes i ${systemName} – rettes dér`;
}

/** The icon of a system maintaining asset fields, or a generic symbol when it has none. */
export function createSourceSystemMark(systemName, iconPath, title) {
    const mark = document.createElement(iconPath ? 'img' : 'i');
    if (iconPath) {
        mark.src = iconPath;
        mark.alt = systemName;
        mark.className = 'sourceSystemIcon';
    } else {
        mark.className = 'pli-data-sharing';
    }
    mark.title = title;
    return mark;
}
