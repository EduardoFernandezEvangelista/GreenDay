/*
 * Carrega alertas da fazenda ativa, exibe o gráfico por severidade
 * e executa operações de leitura/atualização de alertas.
 */

const propriedadeId = obterPropriedadeId();
const headers = cabecalhosAutenticados({ 'Content-Type': 'application/json' });

const escapeHtmlAlerta = (value) => String(value ?? '').replace(/[&<>"']/g, c => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
}[c]));

const SEVERIDADES = [
    { chave: 'BAIXA', classe: 'graf-baixa' },
    { chave: 'MEDIA', classe: 'graf-media' },
    { chave: 'ALTA', classe: 'graf-alta' },
    { chave: 'CRITICA', classe: 'graf-critica' }
];

/** Distribui os alertas dos últimos 7 dias por severidade e desenha as barras. */
function renderizarGraficoAlertas(alertas) {
    const alvo = document.getElementById('grafico-alertas');
    const legenda = document.getElementById('grafico-alertas-legenda');
    if (!alvo) return;

    const lista = Array.isArray(alertas) ? alertas : [];
    const limite = new Date();
    limite.setDate(limite.getDate() - 7);

    const recentes = lista.filter(a => a.criadoEm && new Date(a.criadoEm) >= limite);
    const contagens = SEVERIDADES.map(severidade => ({
        ...severidade,
        total: recentes.filter(a => (a.severidade || '').toUpperCase() === severidade.chave).length
    }));

    const maximo = Math.max(...contagens.map(c => c.total), 1);
    const naoLidos = recentes.filter(a => !a.lido).length;

    alvo.innerHTML = contagens.map(item => {
        const altura = item.total > 0 ? Math.max(6, Math.round(item.total / maximo * 100)) : 2;
        const titulo = item.total > 0
            ? `${item.chave}: ${item.total} alerta(s) nos últimos 7 dias`
            : `${item.chave}: nenhum alerta no período`;
        return `<div class="chart-col" title="${escapeHtmlAlerta(titulo)}"><i style="height:${altura}%"${item.total > 0 ? ` class="${item.classe}"` : ' class="graf-vazio"'}></i><span>${item.chave.charAt(0)}${item.chave.slice(1).toLowerCase()}</span></div>`;
    }).join('');

    if (legenda) {
        legenda.textContent = recentes.length
            ? `${recentes.length} alerta(s) nos últimos 7 dias • ${naoLidos} não lido(s)`
            : 'Nenhum alerta nos últimos 7 dias';
    }
}

async function carregarAlertas() {
    const resposta = await fetch(`/api/propriedades/${propriedadeId}/alertas`, { headers });
    if (!resposta.ok) {
        document.getElementById('lista-alertas-completa').innerHTML =
            '<li>Não foi possível carregar os alertas agora.</li>';
        return;
    }

    const alertas = await resposta.json();
    renderizarGraficoAlertas(alertas);

    document.getElementById('lista-alertas-completa').innerHTML = Array.isArray(alertas) && alertas.length
        ? alertas.map(a => `
        <li>
            <b>${escapeHtmlAlerta(a.severidade || 'INFO')}</b> • ${escapeHtmlAlerta(a.tipo || '')}: ${escapeHtmlAlerta(a.mensagem || '')}
            ${a.lido ? '' : ` <button onclick="marcarLido(${a.id})">Marcar como lido</button>`}
        </li>`).join('')
        : '<li>✓ Nenhum alerta registrado nesta fazenda.</li>';
}

async function marcarLido(id) {
    await fetch(`/api/propriedades/${propriedadeId}/alertas/${id}/marcar-lido`, { method: 'PATCH', headers });
    carregarAlertas();
}

if (propriedadeId) carregarAlertas(); else avisarSemPropriedade('lista-alertas-completa');
