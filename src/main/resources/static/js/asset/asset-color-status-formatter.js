/**
 * Shared Grid.js formatter for the color-coded status columns on the asset list
 * (Kategori, Vurdering af foranstaltninger, Risikovurdering fravalgt, DPIA, TIA vurdering).
 * All of these render one of: a color word (Rød/Orange/Gul/Grøn/Lysgrøn/Hvid/Grå) or "Fravalgt".
 */
const badgeClassByValue = {
    'Fravalgt': 'bg-secondary',
    'Rød': 'bg-red',
    'Orange': 'bg-orange',
    'Gul': 'bg-yellow-500',
    'Grøn': 'bg-green',
    'Lysgrøn': 'bg-green-300',
    'Hvid': 'bg-light text-dark border',
    'Grå': 'bg-secondary'
};

export function formatColorStatus(cell) {
    if (!cell || !badgeClassByValue.hasOwnProperty(cell)) {
        return '';
    }

    const badge = document.createElement('div');
    badge.className = `d-block badge badge-style ${badgeClassByValue[cell]}`;
    badge.textContent = cell;

    return gridjs.html(badge.outerHTML, 'div');
}

const categoryBadgeValues = ['Grøn', 'Gul', 'Hvid', 'Rød'];

/**
 * Category is a choice list the municipality maintains. The original values keep their badge, any other value is plain text.
 */
export function formatCategory(cell) {
    if (!cell) {
        return '';
    }
    if (categoryBadgeValues.includes(cell)) {
        return formatColorStatus(cell);
    }
    return cell;
}
