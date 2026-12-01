/*
 * Sugestões proativas da IA: carrega as últimas sugestões salvas e permite
 * gerar uma nova análise com um clique.
 */
(() => {
    const lista = document.getElementById('ia-sugestoes-lista');
    const botao = document.getElementById('ia-sugestoes-gerar');
    if (!lista) return;

    const propriedadeId = typeof obterPropriedadeId === 'function' ? obterPropriedadeId() : null;
    const headers = typeof cabecalhosAutenticados === 'function'
        ? cabecalhosAutenticados({ 'Content-Type': 'application/json' })
        : { 'Content-Type': 'application/json' };

    function escaparHtml(texto) {
        const div = document.createElement('div');
        div.textContent = texto == null ? '' : String(texto);
        return div.innerHTML;
    }

    function renderizarSugestoes(sugestoes) {
        const itens = Array.isArray(sugestoes) ? sugestoes : [];
        if (!itens.length) {
            lista.innerHTML = '<p>Nenhuma sugestão ainda. Clique em “Gerar agora”.</p>';
            return;
        }
        lista.innerHTML = itens.map(item => `
            <div class="ia-sugestao-item">
                <b>${escaparHtml(item.titulo || item.categoria || 'Sugestão da IA')}</b>
                ${item.categoria ? `<small>${escaparHtml(item.categoria)}</small>` : ''}
                <p>${escaparHtml(item.descricao || item.texto || '')}</p>
            </div>
        `).join('');
    }

    async function carregar() {
        if (!propriedadeId) {
            lista.innerHTML = '<p>Selecione uma propriedade para ver as sugestões.</p>';
            return;
        }
        try {
            const resposta = await fetch(`/api/propriedades/${propriedadeId}/ia/sugestoes`, { headers });
            if (!resposta.ok) throw new Error('falha ao carregar');
            renderizarSugestoes(await resposta.json());
        } catch (erro) {
            lista.innerHTML = '<p>Não foi possível carregar as sugestões agora.</p>';
        }
    }

    botao?.addEventListener('click', async () => {
        if (!propriedadeId || botao.disabled) return;
        botao.disabled = true;
        const original = botao.textContent;
        botao.textContent = 'Gerando...';
        try {
            const resposta = await fetch(`/api/propriedades/${propriedadeId}/ia/sugestoes`, {
                method: 'POST',
                headers
            });
            if (!resposta.ok) throw new Error('falha ao gerar');
            renderizarSugestoes(await resposta.json());
        } catch (erro) {
            lista.innerHTML = '<p>Não foi possível gerar sugestões agora. Tente novamente em instantes.</p>';
        } finally {
            botao.disabled = false;
            botao.textContent = original;
        }
    });

    carregar();
})();
