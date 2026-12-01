/*
 * Navegação contextual do GreenDay.
 *
 * Regra de negócio visual:
 * - /propriedades é a área usada para escolher/gerenciar fazendas;
 * - dashboard, culturas, dispositivos IoT, clima, alertas, irrigação e relatórios
 *   existem dentro do contexto de uma propriedade;
 * - o localStorage serve como memória de apoio, mas a URL continua sendo a
 *   referência principal para o contexto operacional da página.
 */

const paramsNav = new URLSearchParams(window.location.search);
const propriedadeNaUrl = paramsNav.get('propriedadeId');
const paginaDeSelecao = window.location.pathname === '/propriedades';
const dentroDeUmaPropriedade = Boolean(propriedadeNaUrl) && !paginaDeSelecao;

/* Atualiza links para carregarem sempre a propriedade atualmente selecionada. */
document.querySelectorAll('[data-farm-feature]').forEach((link) => {
    link.classList.toggle('hidden', !dentroDeUmaPropriedade);

    if (dentroDeUmaPropriedade) {
        const url = new URL(link.getAttribute('href'), window.location.origin);
        url.searchParams.set('propriedadeId', propriedadeNaUrl);
        link.setAttribute('href', `${url.pathname}${url.search}`);
    }
});

/* Exibe o nome da fazenda ativa no menu lateral. */
const contextoFazenda = document.getElementById('sidebar-property-context');
const nomeFazenda = document.getElementById('sidebar-property-name');

if (dentroDeUmaPropriedade && contextoFazenda) {
    contextoFazenda.classList.remove('hidden');

    fetch(`/api/propriedades/${encodeURIComponent(propriedadeNaUrl)}`, {
        headers: typeof cabecalhosAutenticados === 'function'
            ? cabecalhosAutenticados()
            : {},
        cache: 'no-store'
    })
        .then((response) => {
            if (!response.ok) {
                throw new Error('Não foi possível carregar a fazenda selecionada.');
            }

            return response.json();
        })
        .then((propriedade) => {
            if (nomeFazenda) {
                nomeFazenda.textContent = propriedade.nome || 'Fazenda selecionada';
            }
        })
        .catch(() => {
            if (nomeFazenda) {
                nomeFazenda.textContent = 'Fazenda selecionada';
            }
        });
}

/*
 * Limpa o token e a fazenda atual antes de iniciar uma nova sessão.
 * Isso evita que outra pessoa utilizando o mesmo navegador herde o contexto anterior.
 */
document.getElementById('btn-sair')?.addEventListener('click', (event) => {
    event.preventDefault();
    localStorage.removeItem('greenday_token');
    localStorage.removeItem('greenday_propriedade_id');
    window.location.href = '/logout';
});
