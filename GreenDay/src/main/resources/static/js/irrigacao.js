/*
 * Gerencia a interface de programação, acompanhamento e mudança de estado das irrigações da fazenda ativa.
 */

const propriedadeId = obterPropriedadeId();
const headers = cabecalhosAutenticados({ 'Content-Type': 'application/json' });
let culturas = [];

const $ = (id) => document.getElementById(id);
const escapeHtmlIrr = (value) => String(value ?? '').replace(/[&<>"']/g, c => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
}[c]));

function formatarNumero(valor, casas = 1) {
    const numero = Number(valor);
    if (!Number.isFinite(numero)) return '—';
    return numero.toLocaleString('pt-BR', { minimumFractionDigits: casas, maximumFractionDigits: casas });
}

function formatarDataHora(valor) {
    if (!valor) return '—';
    const data = new Date(valor);
    return Number.isNaN(data.getTime()) ? escapeHtmlIrr(valor) : data.toLocaleString('pt-BR');
}

function calcularVolume(hectares, lamina) {
    if (!Number.isFinite(Number(hectares)) || !Number.isFinite(Number(lamina))) return null;
    return Number(hectares) * 10000 * Number(lamina);
}

function preencherSelectCulturas() {
    const select = $('irrigacao-cultura');
    if (!select) return;

    select.innerHTML = culturas.length
        ? '<option value="">Selecione uma cultura...</option>' + culturas.map(c =>
            `<option value="${c.id}">${escapeHtmlIrr(c.nome)} • ${formatarNumero(c.areaOcupadaHectares, 2)} ha</option>`
        ).join('')
        : '<option value="">Nenhuma cultura cadastrada</option>';
}

function atualizarReferenciaCultura() {
    const cultura = culturas.find(c => String(c.id) === String($('irrigacao-cultura')?.value));
    const alvo = $('referencia-cultura-irrigacao');
    const volumeAlvo = $('volume-estimado-irrigacao');

    if (!cultura) {
        if (alvo) alvo.textContent = 'Selecione uma cultura para consultar os parâmetros de referência.';
        if (volumeAlvo) volumeAlvo.textContent = 'Volume estimado: —';
        return;
    }

    const agua = cultura.aguaCicloMinMm != null && cultura.aguaCicloMaxMm != null
        ? `${formatarNumero(cultura.aguaCicloMinMm)}–${formatarNumero(cultura.aguaCicloMaxMm)} ${cultura.unidadeAguaReferencia || 'mm'}`
        : 'não informado';
    const fatorP = cultura.fatorDeplecaoMinP != null && cultura.fatorDeplecaoMaxP != null
        ? `${cultura.fatorDeplecaoMinP.toFixed(2)}–${cultura.fatorDeplecaoMaxP.toFixed(2)}`
        : 'não informado';

    if (alvo) {
        alvo.innerHTML = `
            <strong>${escapeHtmlIrr(cultura.nome)}</strong> • ${formatarNumero(cultura.areaOcupadaHectares, 2)} ha
            <br>Referência hídrica: ${escapeHtmlIrr(agua)}
            <br>Fator p: ${escapeHtmlIrr(fatorP)}
            <br>${escapeHtmlIrr(cultura.orientacaoUmidadeSolo || 'Calibrar o sensor no solo local e considerar a fase da cultura.')}`;
    }

    atualizarVolumeEstimado();
}

function atualizarVolumeEstimado() {
    const cultura = culturas.find(c => String(c.id) === String($('irrigacao-cultura')?.value));
    const lamina = Number($('irrigacao-lamina')?.value);
    const alvo = $('volume-estimado-irrigacao');
    if (!cultura || !Number.isFinite(lamina) || lamina <= 0) {
        if (alvo) alvo.textContent = 'Volume estimado: —';
        return;
    }
    const litros = calcularVolume(cultura.areaOcupadaHectares, lamina);
    if (alvo) alvo.textContent = litros != null
        ? `Volume estimado: ${formatarNumero(litros, 0)} L`
        : 'Volume estimado: informe a área da cultura.';
}

async function sugerirLamina() {
    const culturaId = Number($('irrigacao-cultura')?.value);
    const alvo = $('sugestao-ia-irrigacao');
    const botao = $('btn-sugerir-lamina');
    if (!culturaId) {
        alert('Selecione uma cultura antes de pedir a sugestão.');
        return;
    }
    botao.disabled = true;
    const textoOriginal = botao.textContent;
    botao.textContent = 'Calculando...';
    if (alvo) {
        alvo.classList.remove('hidden');
        alvo.textContent = 'Consultando catálogo da cultura, umidade do solo e clima...';
    }
    try {
        const resposta = await fetch(`/api/propriedades/${propriedadeId}/irrigacoes/sugestao`, {
            method: 'POST',
            headers,
            body: JSON.stringify({ culturaId })
        });
        const dados = await resposta.json().catch(() => null);
        if (!resposta.ok) throw new Error(dados?.mensagem || 'Não foi possível calcular a sugestão.');
        const lamina = Number(dados?.laminaMilimetros);
        if (!Number.isFinite(lamina) || lamina <= 0) throw new Error('A sugestão não trouxe uma lâmina válida.');
        $('irrigacao-lamina').value = String(Math.round(lamina * 10) / 10);
        atualizarVolumeEstimado();
        if (alvo) {
            alvo.innerHTML = `<b>Sugestão (${escapeHtmlIrr(dados.fonte || 'CÁLCULO')}):</b> `
                + `${formatarNumero(lamina)} mm — ${escapeHtmlIrr(dados.justificativa || '')}`;
        }
    } catch (erro) {
        if (alvo) alvo.textContent = `Não foi possível sugerir a lâmina: ${erro.message}`;
    } finally {
        botao.disabled = false;
        botao.textContent = textoOriginal;
    }
}

function renderizarPlanoDashboard() {
    const painel = $('painel-plano-irrigacao');
    const detalhes = $('detalhes-plano-irrigacao');
    if (!painel || !detalhes) return;

    if (!culturas.length) {
        painel.classList.remove('hidden');
        $('titulo-cultura-irrigacao').textContent = 'Nenhuma cultura cadastrada';
        detalhes.innerHTML = '<div class="empty-state"><p>Cadastre uma cultura antes de programar uma irrigação específica.</p></div>';
        return;
    }

    const c = culturas[0];
    painel.classList.remove('hidden');
    $('titulo-cultura-irrigacao').textContent = `Planejamento de referência • ${c.nome}`;
    detalhes.innerHTML = culturas.slice(0, 6).map(item => `
        <article class="recommendation-card">
            <strong>${escapeHtmlIrr(item.nome)}</strong>
            <span>Área: ${formatarNumero(item.areaOcupadaHectares, 2)} ha</span>
            <span>Água de referência: ${item.aguaCicloMinMm != null ? `${formatarNumero(item.aguaCicloMinMm)}–${formatarNumero(item.aguaCicloMaxMm)} ${escapeHtmlIrr(item.unidadeAguaReferencia || 'mm')}` : 'não informada'}</span>
            <small>${escapeHtmlIrr(item.orientacaoUmidadeSolo || 'Calibrar o sensor no solo local.')}</small>
        </article>`).join('');
}

async function carregarCulturas() {
    if (!propriedadeId) {
        avisarSemPropriedade('tabela-irrigacoes');
        return;
    }
    const resposta = await fetch(`/api/propriedades/${propriedadeId}/culturas`, { headers });
    if (!resposta.ok) throw new Error('Não foi possível carregar as culturas.');
    culturas = await resposta.json();
    preencherSelectCulturas();
    renderizarPlanoDashboard();
}

async function carregarIrrigacoes() {
    if (!propriedadeId) return;
    const resposta = await fetch(`/api/propriedades/${propriedadeId}/irrigacoes`, { headers });
    if (!resposta.ok) throw new Error('Não foi possível carregar as irrigações.');
    const irrigacoes = await resposta.json();
    renderizarGraficoAgua(irrigacoes);
    const tbody = document.querySelector('#tabela-irrigacoes tbody');

    tbody.innerHTML = irrigacoes.length ? irrigacoes.map(i => `
        <tr>
            <td><b>${escapeHtmlIrr(i.culturaNome || 'Cultura não informada')}</b></td>
            <td>${formatarDataHora(i.programadaPara)}</td>
            <td>${i.laminaMilimetros != null ? `${formatarNumero(i.laminaMilimetros)} mm` : '—'}</td>
            <td>${i.volumeEstimadoLitros != null ? `${formatarNumero(i.volumeEstimadoLitros, 0)} L` : '—'}</td>
            <td>${formatarDataHora(i.inicio)}</td>
            <td>${formatarDataHora(i.fim)}</td>
            <td>${escapeHtmlIrr(i.status)}</td>
            <td>
                ${i.status === 'AGENDADA' ? `<button onclick="iniciarIrrigacao(${i.id})">Iniciar</button>` : ''}
                ${i.status === 'EM_ANDAMENTO' ? `<button onclick="concluirIrrigacao(${i.id})">Concluir</button>` : ''}
                ${(i.status === 'AGENDADA' || i.status === 'EM_ANDAMENTO') ? `<button onclick="cancelarIrrigacao(${i.id})">Cancelar</button>` : ''}
            </td>
        </tr>`).join('') : '<tr><td colspan="8">Nenhuma irrigação cadastrada para esta fazenda.</td></tr>';
}

async function iniciarIrrigacao(id) {
    await fetch(`/api/propriedades/${propriedadeId}/irrigacoes/${id}/iniciar`, { method: 'PATCH', headers });
    await carregarIrrigacoes();
}

async function concluirIrrigacao(id) {
    const volumeLitros = Number(prompt('Volume realmente utilizado (litros):', '0'));
    if (!Number.isFinite(volumeLitros) || volumeLitros <= 0) return;

    const resposta = await fetch(`/api/propriedades/${propriedadeId}/irrigacoes/${id}/concluir`, {
        method: 'PATCH', headers, body: JSON.stringify({ volumeLitros })
    });
    if (!resposta.ok) return alert('Não foi possível concluir a irrigação.');
    await carregarIrrigacoes();
}

async function cancelarIrrigacao(id) {
    if (!confirm('Cancelar esta irrigação?')) return;
    await fetch(`/api/propriedades/${propriedadeId}/irrigacoes/${id}/cancelar`, { method: 'PATCH', headers });
    await carregarIrrigacoes();
}

function abrirModalIrrigacao() {
    const modal = $('modal-agendar-irrigacao');
    if (!modal) return;
    modal.classList.remove('hidden');
    modal.setAttribute('aria-hidden', 'false');
}

/**
 * Gráfico de água aplicada por dia (últimos 7 dias).
 * Soma o volume real das irrigações concluídas e, na falta dele,
 * o volume estimado das operações ainda não concluídas daquele dia.
 */
function renderizarGraficoAgua(irrigacoes) {
    const alvo = $('grafico-agua-semana');
    const legenda = $('grafico-agua-legenda');
    if (!alvo) return;

    const lista = Array.isArray(irrigacoes) ? irrigacoes : [];
    const chaveDia = (data) => {
        const d = new Date(data);
        return Number.isNaN(d.getTime()) ? null
            : `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    };
    const dias = [];
    for (let i = 6; i >= 0; i--) {
        const dia = new Date();
        dia.setDate(dia.getDate() - i);
        dias.push({ chave: chaveDia(dia), rotulo: dia.toLocaleDateString('pt-BR', { weekday: 'short' }).replace('.', ''), total: 0, operacoes: 0 });
    }

    let totalSemana = 0;
    lista.forEach(irrigacao => {
        const referencia = irrigacao.status === 'CONCLUIDA' && irrigacao.volumeLitros != null
            ? Number(irrigacao.volumeLitros)
            : (irrigacao.status !== 'CANCELADA' ? Number(irrigacao.volumeEstimadoLitros) : NaN);

        const momento = irrigacao.fim || irrigacao.inicio || irrigacao.programadaPara;
        if (!momento || !Number.isFinite(referencia) || referencia <= 0) return;

        const chave = chaveDia(momento);
        const dia = dias.find(d => d.chave === chave);
        if (dia) {
            dia.total += referencia;
            dia.operacoes += 1;
            totalSemana += referencia;
        }
    });

    const maximo = Math.max(...dias.map(d => d.total), 0);
    alvo.innerHTML = dias.map(dia => {
        const altura = maximo > 0 && dia.total > 0 ? Math.max(4, Math.round(dia.total / maximo * 100)) : 2;
        const titulo = dia.total > 0
            ? `${dia.rotulo}: ${formatarNumero(dia.total, 0)} L em ${dia.operacoes} operação(ões)`
            : `${dia.rotulo}: nenhuma água aplicada`;
        return `<div class="chart-col" title="${escapeHtmlIrr(titulo)}"><i style="height:${altura}%"${dia.total > 0 ? ' class="graf-agua"' : ' class="graf-vazio"'}></i><span>${escapeHtmlIrr(dia.rotulo)}</span></div>`;
    }).join('');

    if (legenda) {
        legenda.textContent = lista.length
            ? `Total de ${formatarNumero(totalSemana, 0)} L na semana • ${lista.length} operação(ões) registrada(s)`
            : 'Nenhuma irrigação registrada na fazenda ainda';
    }
}

function fecharModalIrrigacao() {
    const modal = $('modal-agendar-irrigacao');
    if (!modal) return;
    modal.classList.add('hidden');
    modal.setAttribute('aria-hidden', 'true');
}

$('btn-agendar-irrigacao')?.addEventListener('click', abrirModalIrrigacao);
$('fechar-modal-irrigacao')?.addEventListener('click', fecharModalIrrigacao);
$('cancelar-modal-irrigacao')?.addEventListener('click', fecharModalIrrigacao);
$('irrigacao-cultura')?.addEventListener('change', () => {
    const alvo = $('sugestao-ia-irrigacao');
    if (alvo) alvo.classList.add('hidden');
    atualizarReferenciaCultura();
});
$('btn-sugerir-lamina')?.addEventListener('click', sugerirLamina);
$('btn-executar-auto')?.addEventListener('click', async () => {
    const botao = $('btn-executar-auto');
    if (botao) botao.disabled = true;
    try {
        const resposta = await fetch(`/api/propriedades/${propriedadeId}/irrigacoes/auto/executar`, {
            method: 'POST',
            headers
        });
        if (!resposta.ok) throw new Error('Não foi possível executar a rotina automática.');
        await carregarIrrigacoes();
        alert('Rotina automática executada. Agendamentos e irrigações devidas foram processados.');
    } catch (error) {
        alert(error.message);
    } finally {
        if (botao) botao.disabled = false;
    }
});
$('irrigacao-lamina')?.addEventListener('input', atualizarVolumeEstimado);
$('form-irrigacao')?.addEventListener('submit', async (event) => {
    event.preventDefault();

    const payload = {
        culturaId: Number($('irrigacao-cultura').value),
        programadaPara: $('irrigacao-programada').value,
        laminaMilimetros: Number($('irrigacao-lamina').value),
        observacao: $('irrigacao-observacao').value,
        automatica: false
    };

    const resposta = await fetch(`/api/propriedades/${propriedadeId}/irrigacoes`, {
        method: 'POST',
        headers,
        body: JSON.stringify(payload)
    });

    if (!resposta.ok) {
        const erro = await resposta.text();
        alert(erro || 'Não foi possível agendar a irrigação.');
        return;
    }

    event.target.reset();
    atualizarReferenciaCultura();
    fecharModalIrrigacao();
    await carregarIrrigacoes();
});

(async function inicializar() {
    if (!propriedadeId) {
        avisarSemPropriedade('tabela-irrigacoes');
        return;
    }

    try {
        await carregarCulturas();
        await carregarIrrigacoes();
    } catch (error) {
        console.error(error);
        alert('Não foi possível carregar os dados de irrigação.');
    }
})();
