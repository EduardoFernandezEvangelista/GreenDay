// Contexto compartilhado das páginas do GreenDay.
function obterPropriedadeId() {
    const params = new URLSearchParams(window.location.search);
    const idNaUrl = params.get('propriedadeId');

    if (idNaUrl) {
        localStorage.setItem('greenday_propriedade_id', idNaUrl);
        return idNaUrl;
    }

    // A tela de seleção é global e nunca deve herdar uma fazenda apenas porque
    // o navegador guardou um ID antigo. Para as páginas operacionais, o backend
    // também exige a propriedade na URL; o localStorage serve apenas como memória
    // auxiliar durante a navegação do frontend.
    if (window.location.pathname === '/propriedades') return null;
    return localStorage.getItem('greenday_propriedade_id');
}

function cabecalhosAutenticados(extra = {}) {
    const headers = Object.assign({}, extra);
    const token = localStorage.getItem('greenday_token');
    // O login normal usa cookie HTTP-only. Só envia Bearer se existir token real.
    if (token && token !== 'null' && token !== 'undefined') headers.Authorization = `Bearer ${token}`;
    return headers;
}

function avisarSemPropriedade(elementId) {
    const el = document.getElementById(elementId);
    if (el) el.innerHTML = '<div class="empty-state"><div class="empty-icon">🏡</div><h3>Escolha uma propriedade</h3><p>Para usar esta área, selecione ou cadastre uma propriedade primeiro.</p><a class="btn-link" href="/propriedades">Ir para propriedades →</a></div>';
}

document.addEventListener('DOMContentLoaded', () => {
    /*
     * Somente a propriedade realmente presente na URL representa o contexto
     * da página atual. O localStorage é uma memória de apoio, não a fonte de
     * autorização nem um motivo para liberar funcionalidades em /propriedades.
     */
    const propriedadeIdNaUrl = new URLSearchParams(window.location.search).get('propriedadeId');

    if (!propriedadeIdNaUrl) return;

    document.querySelectorAll('nav.navbar a[data-farm-feature]').forEach((link) => {
        const url = new URL(link.getAttribute('href'), window.location.origin);
        url.searchParams.set('propriedadeId', propriedadeIdNaUrl);
        link.setAttribute('href', url.pathname + url.search);
    });
});
