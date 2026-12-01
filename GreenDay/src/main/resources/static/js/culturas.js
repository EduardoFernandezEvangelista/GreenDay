/*
 * Página de culturas da propriedade atualmente selecionada.
 *
 * A regra principal desta tela é simples:
 *
 * 1. A cultura concreta pertence à propriedade selecionada.
 * 2. O usuário escolhe uma cultura do catálogo técnico do GreenDay.
 * 3. O catálogo fornece automaticamente as especificações de referência.
 * 4. A busca e os filtros ajudam a encontrar a cultura sem obrigar o usuário
 *    a navegar por uma lista enorme.
 * 5. Depois de cadastrada, a cultura concreta pode ser aberta para consulta
 *    das suas características técnicas e dos seus dados dentro da fazenda.
 *
 * O frontend apenas apresenta e facilita a operação. A validação definitiva
 * continua no backend.
 */

const propriedadeId = obterPropriedadeId();
const headers = cabecalhosAutenticados({ 'Content-Type': 'application/json' });

let culturasCache = [];
let catalogoRegional = [];
let catalogoCompleto = [];
let propriedadeContexto = null;
let modoCatalogo = 'regional';

const c$ = (selector) => document.querySelector(selector);

async function cReq(url, options = {}) {
    const response = await fetch(url, options);

    if (!response.ok) {
        let message = 'Não foi possível concluir a operação.';

        try {
            const body = await response.json();
            message = body.mensagem || body.message || message;
        } catch {
            // Alguns erros podem retornar resposta vazia ou HTML.
        }

        throw new Error(message);
    }

    return response.status === 204 ? null : response.json();
}

function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, character => ({
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
    }[character]));
}

function formatarFaixa(min, max, unidade = '') {
    if (min == null && max == null) return 'Não informado';
    if (min == null) return `${max}${unidade ? ` ${unidade}` : ''}`;
    if (max == null) return `${min}${unidade ? ` ${unidade}` : ''}`;
    return `${min} a ${max}${unidade ? ` ${unidade}` : ''}`;
}

function formatarData(data) {
    if (!data) return 'Não informado';

    const partes = String(data).split('-');
    if (partes.length !== 3) return data;

    return `${partes[2]}/${partes[1]}/${partes[0]}`;
}

function diasEntreHojeE(data) {
    if (!data) return null;

    const alvo = new Date(`${data}T00:00:00`);
    if (Number.isNaN(alvo.getTime())) return null;

    const hoje = new Date();
    hoje.setHours(0, 0, 0, 0);
    return Math.round((alvo - hoje) / 86400000);
}

function catalogoAtual() {
    return modoCatalogo === 'regional' && catalogoRegional.length
        ? catalogoRegional
        : catalogoCompleto;
}

function montarCategorias() {
    const select = c$('#filtro-catalogo-categoria');
    if (!select) return;

    const categorias = [...new Set(
        catalogoAtual()
            .map(cultura => cultura.categoria)
            .filter(Boolean)
            .sort((a, b) => a.localeCompare(b, 'pt-BR'))
    )];

    const valorAtual = select.value;
    select.innerHTML = '<option value="">Todas as categorias</option>' + categorias
        .map(categoria => `<option value="${escapeHtml(categoria)}">${escapeHtml(categoria)}</option>`)
        .join('');

    if (categorias.includes(valorAtual)) {
        select.value = valorAtual;
    }
}

function filtrarCatalogo() {
    const busca = (c$('#busca-catalogo-cultura')?.value || '').toLowerCase().trim();
    const categoria = c$('#filtro-catalogo-categoria')?.value || '';
    const selecionadoId = c$('#cultura-catalogo')?.value || '';

    const filtradas = catalogoAtual().filter(cultura => {
        const textoBusca = [
            cultura.nome,
            cultura.nomeCientifico,
            cultura.codigo,
            cultura.categoria
        ]
            .filter(Boolean)
            .join(' ')
            .toLowerCase();

        const combinaBusca = !busca || textoBusca.includes(busca);
        const combinaCategoria = !categoria || cultura.categoria === categoria;

        return combinaBusca && combinaCategoria;
    });

    renderCatalogoSelect(selecionadoId, filtradas);
}

function renderCatalogoSelect(selecionadoId = '', lista = catalogoAtual()) {
    const select = c$('#cultura-catalogo');
    if (!select) return;

    select.innerHTML = '<option value="">Selecione um cultivo...</option>' + lista
        .map(cultura => {
            const detalheRegional = modoCatalogo === 'regional' ? ' · recomendado para a UF' : '';
            return `<option value="${cultura.id}">${escapeHtml(cultura.nome)}${detalheRegional}</option>`;
        })
        .join('');

    select.value = selecionadoId ? String(selecionadoId) : '';

    const total = c$('#catalogo-contador');
    if (total) {
        total.textContent = `${lista.length} ${lista.length === 1 ? 'cultura encontrada' : 'culturas encontradas'}`;
    }

    const legenda = c$('#catalogo-regional-info');
    const uf = propriedadeContexto?.uf || '';

    if (legenda) {
        if (modoCatalogo === 'regional' && uf) {
            legenda.textContent = `Catálogo contextual da propriedade · ${propriedadeContexto.estado || uf} (${uf}). O sistema prioriza as culturas cadastradas para essa UF.`;
        } else if (modoCatalogo === 'regional') {
            legenda.textContent = 'A propriedade ainda não possui uma UF identificada. O catálogo regional não pode ser filtrado.';
        } else {
            legenda.textContent = 'Catálogo completo do GreenDay. Use as recomendações regionais como filtro inicial quando disponíveis.';
        }
    }
}

function mostrarInformacoesCultivo(id) {
    const info = c$('#cultura-info');
    const cultura = catalogoAtual().find(item => String(item.id) === String(id))
        || catalogoCompleto.find(item => String(item.id) === String(id));

    if (!info || !cultura) {
        info?.classList.add('hidden');
        return;
    }

    const temperatura = formatarFaixa(
        cultura.temperaturaIdealMinC,
        cultura.temperaturaIdealMaxC,
        '°C'
    );
    const agua = formatarFaixa(
        cultura.aguaCicloMinMm,
        cultura.aguaCicloMaxMm,
        cultura.unidadeAguaReferencia || 'mm'
    );
    const ph = formatarFaixa(cultura.phMin, cultura.phMax);
    const ciclo = cultura.cicloReferencia
        || (cultura.cicloMedioDias ? `aprox. ${cultura.cicloMedioDias} dias` : 'Não informado');

    const deplecao = cultura.fatorDeplecaoMinP != null && cultura.fatorDeplecaoMaxP != null
        ? `${cultura.fatorDeplecaoMinP.toFixed(2)} a ${cultura.fatorDeplecaoMaxP.toFixed(2)}`
        : 'Não definido';

    info.classList.remove('hidden');
    info.innerHTML = `
        <div class="culture-info-head">
            <div>
                <span class="eyebrow-page">ESPECIFICAÇÃO TÉCNICA</span>
                <h3>${escapeHtml(cultura.nome)}</h3>
                <small>${escapeHtml(cultura.nomeCientifico || cultura.categoria || 'Cultivo do catálogo')}</small>
            </div>
            <span class="catalogo-badge">${escapeHtml(cultura.categoria || 'Cultivo')}</span>
        </div>

        <div class="culture-spec-grid">
            <div><b>${escapeHtml(temperatura)}</b><span>Temperatura ideal</span></div>
            <div><b>${escapeHtml(agua)}</b><span>Referência hídrica</span></div>
            <div><b>${escapeHtml(ph)}</b><span>Faixa de pH</span></div>
            <div><b>${escapeHtml(ciclo)}</b><span>Ciclo de referência</span></div>
        </div>

        <div class="culture-info-copy">
            <p><strong>Clima preferencial:</strong> ${escapeHtml(cultura.climaPreferencial || 'Não informado')}</p>
            <p><strong>Umidade do solo:</strong> ${escapeHtml(cultura.orientacaoUmidadeSolo || 'Monitorar a disponibilidade de água e calibrar o sensor no solo local.')}</p>
            <p><strong>Fase crítica:</strong> ${escapeHtml(cultura.faseCritica || 'Não informada')}</p>
            <p><strong>Sensibilidade hídrica:</strong> ${escapeHtml(cultura.sensibilidadeAgua || 'Não classificada')}</p>
            <p><strong>Fator p:</strong> ${escapeHtml(deplecao)}</p>
            <p><strong>Descrição:</strong> ${escapeHtml(cultura.descricao || 'Sem descrição cadastrada.')}</p>
        </div>

        <small class="culture-source"><strong>Fonte:</strong> ${escapeHtml(cultura.fonte || 'Catálogo GreenDay')}</small>
    `;
}

/**
 * Gráfico de área ocupada por cultivo (hectares).
 * Mostra até os 7 maiores cultivos; a escala é relativa à maior área,
 * com os valores exatos no tooltip de cada barra.
 */
function renderizarGraficoCulturas() {
    const alvo = c$('#grafico-culturas');
    const legenda = c$('#grafico-culturas-legenda');
    if (!alvo) return;

    const cultivos = culturasCache
        .filter(cultura => cultura.areaOcupadaHectares != null && Number(cultura.areaOcupadaHectares) > 0)
        .sort((a, b) => Number(b.areaOcupadaHectares) - Number(a.areaOcupadaHectares))
        .slice(0, 7);

    const areaTotal = culturasCache.reduce(
        (soma, cultura) => soma + (Number(cultura.areaOcupadaHectares) || 0), 0);
    const maximo = Math.max(...cultivos.map(cultura => Number(cultura.areaOcupadaHectares)), 0);

    alvo.innerHTML = cultivos.length
        ? cultivos.map(cultura => {
            const area = Number(cultura.areaOcupadaHectares);
            const altura = Math.max(6, Math.round(area / maximo * 100));
            const titulo = `${cultura.nome}: ${area.toLocaleString('pt-BR', { maximumFractionDigits: 2 })} ha` +
                (cultura.dataPlantio ? ` • plantio ${formatarData(cultura.dataPlantio)}` : '');

            return `<div class="chart-col" title="${escapeHtml(titulo)}"><i style="height:${altura}%" class="graf-cultura"></i><span>${escapeHtml(cultura.nome.length > 9 ? `${cultura.nome.slice(0, 8)}…` : cultura.nome)}</span></div>`;
        }).join('')
        : '';

    if (legenda) {
        legenda.textContent = cultivos.length
            ? `${culturasCache.length} cultivo(s) cadastrado(s) • ${areaTotal.toLocaleString('pt-BR', { maximumFractionDigits: 2 })} ha no total`
            : 'Cadastre a área de um cultivo para ver a distribuição';
    }
}

function setModoCatalogo(modo) {    modoCatalogo = modo;

    document.querySelectorAll('input[name="modo-catalogo"]').forEach(input => {
        input.checked = input.value === modo;
    });

    montarCategorias();
    filtrarCatalogo();

    const valorAtual = c$('#cultura-catalogo')?.value;
    if (valorAtual) mostrarInformacoesCultivo(valorAtual);
}

function abrirCultura(cultura = null) {
    esconderPesquisaIa();
    c$('#form-cultura').reset();
    c$('#cultura-id').value = cultura?.id || '';
    c$('#cultura-modal-titulo').textContent = cultura ? 'Editar cultivo' : 'Adicionar cultivo';
    c$('#cultura-variedade').value = cultura?.variedade || '';
    c$('#cultura-area').value = cultura?.areaOcupadaHectares ?? '';
    c$('#cultura-plantio').value = cultura?.dataPlantio || '';

    /*
     * Ao editar, a cultura já cadastrada é a fonte de verdade para a seleção.
     * Se ela não estiver entre as opções regionais atuais, mudamos para o
     * catálogo completo para não transformar uma edição em erro de interface.
     */
    if (cultura?.catalogoCulturaId && !catalogoRegional.some(item => String(item.id) === String(cultura.catalogoCulturaId))) {
        modoCatalogo = 'all';
    } else {
        modoCatalogo = 'regional';
    }

    c$('#busca-catalogo-cultura').value = '';
    c$('#filtro-catalogo-categoria').value = '';

    document.querySelectorAll('input[name="modo-catalogo"]').forEach(input => {
        input.checked = input.value === modoCatalogo;
    });

    montarCategorias();
    renderCatalogoSelect(cultura?.catalogoCulturaId || '');
    mostrarInformacoesCultivo(cultura?.catalogoCulturaId || '');

    c$('#modal-cultura').classList.remove('hidden');
}

function fecharCultura() {
    c$('#modal-cultura')?.classList.add('hidden');
}

function abrirEspecificacoes(cultura) {
    const modal = c$('#modal-especificacoes-cultura');
    const corpo = c$('#especificacoes-cultura-corpo');
    if (!modal || !corpo || !cultura) return;

    const diasParaColheita = diasEntreHojeE(cultura.previsaoColheita);
    let acompanhamentoColheita = 'Não calculado';

    if (diasParaColheita != null) {
        acompanhamentoColheita = diasParaColheita > 0
            ? `${diasParaColheita} dias restantes`
            : diasParaColheita === 0
                ? 'Previsão para hoje'
                : `${Math.abs(diasParaColheita)} dias após a previsão`;
    }

    const temperatura = formatarFaixa(cultura.temperaturaIdealMinC, cultura.temperaturaIdealMaxC, '°C');
    const temperaturaExtremos = formatarFaixa(cultura.temperaturaMinC, cultura.temperaturaMaxC, '°C');
    const agua = formatarFaixa(cultura.aguaCicloMinMm, cultura.aguaCicloMaxMm, cultura.unidadeAguaReferencia || 'mm');
    const ph = formatarFaixa(cultura.phMin, cultura.phMax);
    const fatorP = cultura.fatorDeplecaoMinP != null && cultura.fatorDeplecaoMaxP != null
        ? `${cultura.fatorDeplecaoMinP.toFixed(2)} a ${cultura.fatorDeplecaoMaxP.toFixed(2)}`
        : 'Não informado';

    corpo.innerHTML = `
        <div class="culture-detail-hero">
            <div class="culture-detail-icon">🌱</div>
            <div>
                <span class="eyebrow-page">CULTIVO DA FAZENDA</span>
                <h2>${escapeHtml(cultura.nome)}</h2>
                <p>${escapeHtml(cultura.nomeCientifico || 'Nome científico não informado')}</p>
            </div>
        </div>

        <div class="culture-detail-section">
            <h3>Dados deste cultivo</h3>
            <div class="culture-detail-grid">
                <div><span>Variedade</span><b>${escapeHtml(cultura.variedade || 'Não informada')}</b></div>
                <div><span>Área ocupada</span><b>${cultura.areaOcupadaHectares != null ? `${escapeHtml(cultura.areaOcupadaHectares)} ha` : 'Não informada'}</b></div>
                <div><span>Data do plantio</span><b>${escapeHtml(formatarData(cultura.dataPlantio))}</b></div>
                <div><span>Colheita estimada</span><b>${escapeHtml(formatarData(cultura.previsaoColheita))}</b></div>
                <div><span>Acompanhamento</span><b>${escapeHtml(acompanhamentoColheita)}</b></div>
                <div><span>Categoria</span><b>${escapeHtml(cultura.categoria || 'Não informada')}</b></div>
            </div>
        </div>

        <div class="culture-detail-section">
            <h3>Planejamento de irrigação</h3>
            <div class="culture-detail-grid">
                <div><span>Referência hídrica</span><b>${escapeHtml(agua)}</b></div>
                <div><span>Fator p</span><b>${escapeHtml(fatorP)}</b></div>
                <div><span>Controle de umidade</span><b>${escapeHtml(cultura.orientacaoUmidadeSolo || 'Calibrar o sensor no solo local')}</b></div>
                <div><span>Operação</span><b>Agendada por cultura</b></div>
            </div>
            <p class="culture-detail-copy">Cada irrigação desta fazenda deve ser vinculada a este cultivo. A quantidade de água de referência do catálogo representa o ciclo e não deve ser usada automaticamente como lâmina de uma única aplicação.</p>
        </div>

        <div class="culture-detail-section">
            <h3>Especificações técnicas de referência</h3>
            <div class="culture-detail-grid">
                <div><span>Temperatura ideal</span><b>${escapeHtml(temperatura)}</b></div>
                <div><span>Faixa térmica de referência</span><b>${escapeHtml(temperaturaExtremos)}</b></div>
                <div><span>Necessidade hídrica</span><b>${escapeHtml(agua)}</b></div>
                <div><span>pH recomendado</span><b>${escapeHtml(ph)}</b></div>
                <div><span>Fator p</span><b>${escapeHtml(fatorP)}</b></div>
                <div><span>Sensibilidade à água</span><b>${escapeHtml(cultura.sensibilidadeAgua || 'Não classificada')}</b></div>
            </div>
            <div class="culture-detail-copy">
                <p><strong>Clima preferencial:</strong> ${escapeHtml(cultura.climaPreferencial || 'Não informado')}</p>
                <p><strong>Orientação de umidade do solo:</strong> ${escapeHtml(cultura.orientacaoUmidadeSolo || 'Não informada')}</p>
                <p><strong>Fase crítica:</strong> ${escapeHtml(cultura.faseCritica || 'Não informada')}</p>
                <p><strong>Descrição:</strong> ${escapeHtml(cultura.descricao || 'Sem descrição cadastrada.')}</p>
                <p><strong>Fonte:</strong> ${escapeHtml(cultura.fonte || 'Catálogo GreenDay')}</p>
            </div>
        </div>

        <div class="culture-detail-note">
            <strong>⚠️ Informação de referência:</strong>
            os parâmetros do catálogo ajudam o GreenDay a contextualizar a fazenda,
            mas não substituem análise de solo, conhecimento do cultivar, estágio da cultura
            ou orientação agronômica local.
        </div>
    `;

    modal.classList.remove('hidden');
}

function fecharEspecificacoes() {
    c$('#modal-especificacoes-cultura')?.classList.add('hidden');
}

async function carregarContexto() {
    if (!propriedadeId) {
        avisarSemPropriedade('context-cultura');
        return false;
    }

    try {
        propriedadeContexto = await cReq(`/api/propriedades/${propriedadeId}`, {
            headers: cabecalhosAutenticados()
        });

        c$('#context-cultura').innerHTML = `
            🏡 Fazenda: <b>${escapeHtml(propriedadeContexto.nome)}</b>
            ${propriedadeContexto.cidade ? ` · ${escapeHtml(propriedadeContexto.cidade)}` : ''}
            ${propriedadeContexto.uf ? ` · <b>${escapeHtml(propriedadeContexto.uf)}</b>` : ''}
            <a href="/propriedades">trocar</a>`;

        return true;
    } catch {
        return false;
    }
}

async function carregarCatalogoCulturas() {
    const uf = propriedadeContexto?.uf || '';

    const [regional, completo] = await Promise.all([
        uf
            ? cReq(`/api/catalogo/culturas?uf=${encodeURIComponent(uf)}`, { headers: cabecalhosAutenticados() })
            : Promise.resolve([]),
        cReq('/api/catalogo/culturas', { headers: cabecalhosAutenticados() })
    ]);

    catalogoRegional = regional || [];
    catalogoCompleto = completo || [];

    modoCatalogo = catalogoRegional.length ? 'regional' : 'all';

    document.querySelectorAll('input[name="modo-catalogo"]').forEach(input => {
        input.checked = input.value === modoCatalogo;
    });

    montarCategorias();
    filtrarCatalogo();

    if (!catalogoCompleto.length) {
        throw new Error('O catálogo de culturas está vazio. Verifique os dados de referência do sistema.');
    }
}

async function carregarCulturas() {
    if (!propriedadeId) return;

    try {
        culturasCache = await cReq(`/api/propriedades/${propriedadeId}/culturas`, { headers });
        renderizarGraficoCulturas();
        const tbody = c$('#tabela-culturas tbody');

        tbody.innerHTML = culturasCache.length
            ? culturasCache.map(cultura => `
                <tr class="culture-row-clickable" data-view="${cultura.id}" title="Clique para ver as especificações">
                    <td>
                        <b>${escapeHtml(cultura.nome)}</b>
                        <small class="table-subtext">${escapeHtml(cultura.categoria || 'Cultivo')}</small>
                    </td>
                    <td>${escapeHtml(cultura.variedade || '—')}</td>
                    <td>${escapeHtml(formatarData(cultura.dataPlantio))}</td>
                    <td>${escapeHtml(formatarData(cultura.previsaoColheita))}</td>
                    <td>${cultura.areaOcupadaHectares ?? '—'}</td>
                    <td>
                        <button data-view="${cultura.id}">Ver especificações</button>
                        <button data-edit="${cultura.id}">Editar</button>
                        <button data-delete="${cultura.id}">Excluir</button>
                    </td>
                </tr>`
            ).join('')
            : '<tr><td colspan="6" class="table-empty">Nenhum cultivo cadastrado ainda.</td></tr>';
    } catch (error) {
        console.error(error);
    }
}

let pesquisaIaTimer = null;
let culturaPesquisada = null;

function normalizarBusca(texto) {
    return String(texto || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim();
}

function culturaExisteNoCatalogo(termo) {
    return catalogoAtual().some(item => {
        const nome = normalizarBusca(item.nome);
        return nome.includes(termo) || termo.includes(nome);
    });
}

function esconderPesquisaIa() {
    clearTimeout(pesquisaIaTimer);
    culturaPesquisada = null;
    const painel = c$('#cultura-pesquisa-ia');
    if (painel) {
        painel.classList.add('hidden');
        painel.innerHTML = '<strong>✨ Pesquisa com IA</strong>';
    }
}

async function pesquisarCulturaIa(termo) {
    const painel = c$('#cultura-pesquisa-ia');
    if (!painel) return;

    painel.classList.remove('hidden');
    painel.innerHTML = `<strong>✨ Pesquisa com IA</strong><br>A IA está pesquisando informações sobre "${escapeHtml(termo)}"...`;

    try {
        culturaPesquisada = await cReq('/api/catalogo/culturas/pesquisar', {
            method: 'POST',
            headers,
            body: JSON.stringify({ nome: termo })
        });

        const dados = culturaPesquisada;
        const agua = formatarFaixa(dados.aguaCicloMinMm, dados.aguaCicloMaxMm, 'mm/ciclo');
        const ciclo = dados.cicloMedioDias ? `aprox. ${dados.cicloMedioDias} dias` : 'Não informado';

        painel.innerHTML = `
            <strong>✨ Pesquisa com IA — ${escapeHtml(dados.nome)}</strong>
            <p><b>Nome científico:</b> ${escapeHtml(dados.nomeCientifico || 'Não informado')}</p>
            <p><b>Categoria:</b> ${escapeHtml(dados.categoria || 'Não informada')}</p>
            <p><b>Ciclo:</b> ${escapeHtml(ciclo)} | <b>Referência hídrica:</b> ${escapeHtml(agua)}</p>
            <p><b>Clima:</b> ${escapeHtml(dados.climaPreferencial || 'Não informado')}</p>
            <p><b>Solo:</b> ${escapeHtml(dados.soloIdeal || 'Não informado')}</p>
            <p><b>Irrigação:</b> ${escapeHtml(dados.manejoIrrigacao || 'Não informado')}</p>
            <p><b>Pragas principais:</b> ${escapeHtml(dados.principaisPragas || 'Não informado')}</p>
            <p><b>Descrição:</b> ${escapeHtml(dados.descricao || 'Sem descrição')}</p>
            <small>Informações de referência geradas por IA. Confirme com um engenheiro agrônomo antes de adotar.</small>
            <div class="modal-actions">
                <button type="button" class="btn-secondary" id="cultura-pesquisa-fechar">Fechar</button>
                <button type="button" class="btn-primary" id="cultura-pesquisa-adicionar">Adicionar ao catálogo e selecionar</button>
            </div>
        `;

        c$('#cultura-pesquisa-fechar')?.addEventListener('click', esconderPesquisaIa);
        c$('#cultura-pesquisa-adicionar')?.addEventListener('click', async () => {
            const botao = c$('#cultura-pesquisa-adicionar');
            if (botao) botao.disabled = true;
            try {
                const salva = await cReq('/api/catalogo/culturas/adicionar', {
                    method: 'POST',
                    headers,
                    body: JSON.stringify(dados)
                });
                if (!catalogoCompleto.some(item => String(item.id) === String(salva.id))) {
                    catalogoCompleto.push(salva);
                }
                if (!catalogoRegional.some(item => String(item.id) === String(salva.id))) {
                    catalogoRegional.push(salva);
                }
                montarCategorias();
                renderCatalogoSelect(salva.id);
                mostrarInformacoesCultivo(salva.id);
                esconderPesquisaIa();
            } catch (error) {
                alert(error.message);
                if (botao) botao.disabled = false;
            }
        });
    } catch (error) {
        painel.innerHTML = `<strong>✨ Pesquisa com IA</strong><br>${escapeHtml(error.message)}`;
    }
}

c$('#cultura-catalogo')?.addEventListener('change', event => {
    mostrarInformacoesCultivo(event.target.value);
});

c$('#busca-catalogo-cultura')?.addEventListener('input', () => {
    filtrarCatalogo();
    esconderPesquisaIa();

    const termo = normalizarBusca(c$('#busca-catalogo-cultura')?.value);
    if (termo.length < 3 || culturaExisteNoCatalogo(termo)) return;

    pesquisaIaTimer = setTimeout(() => pesquisarCulturaIa(termo), 900);
});
c$('#filtro-catalogo-categoria')?.addEventListener('change', filtrarCatalogo);

document.querySelectorAll('input[name="modo-catalogo"]').forEach(input => {
    input.addEventListener('change', event => setModoCatalogo(event.target.value));
});

c$('#btn-nova-cultura')?.addEventListener('click', () => {
    if (!propriedadeId) {
        alert('Selecione uma propriedade primeiro.');
        return;
    }
    abrirCultura();
});

document.querySelectorAll('[data-close="modal-cultura"]').forEach(
    button => button.addEventListener('click', fecharCultura)
);

document.querySelectorAll('[data-close="modal-especificacoes-cultura"]').forEach(
    button => button.addEventListener('click', fecharEspecificacoes)
);

c$('#modal-cultura')?.addEventListener('click', event => {
    if (event.target.id === 'modal-cultura') fecharCultura();
});

c$('#modal-especificacoes-cultura')?.addEventListener('click', event => {
    if (event.target.id === 'modal-especificacoes-cultura') fecharEspecificacoes();
});

c$('#form-cultura')?.addEventListener('submit', async event => {
    event.preventDefault();

    const id = c$('#cultura-id').value;
    const areaValue = c$('#cultura-area').value.trim();
    const catalogoId = Number(c$('#cultura-catalogo').value);

    if (!catalogoId) {
        alert('Selecione um cultivo do catálogo.');
        return;
    }

    const dados = {
        catalogoCulturaId: catalogoId,
        variedade: c$('#cultura-variedade').value.trim() || null,
        areaOcupadaHectares: areaValue === '' ? null : Number(areaValue),
        dataPlantio: c$('#cultura-plantio').value || null
    };

    try {
        await cReq(
            `/api/propriedades/${propriedadeId}/culturas${id ? `/${id}` : ''}`,
            {
                method: id ? 'PUT' : 'POST',
                headers,
                body: JSON.stringify(dados)
            }
        );

        fecharCultura();
        await carregarCulturas();
    } catch (error) {
        alert(error.message);
    }
});

c$('#tabela-culturas')?.addEventListener('click', async event => {
    const button = event.target.closest('button');
    const row = event.target.closest('tr[data-view]');

    if (button?.dataset.view) {
        const cultura = culturasCache.find(item => String(item.id) === String(button.dataset.view));
        if (cultura) abrirEspecificacoes(cultura);
        return;
    }

    if (button?.dataset.edit) {
        const cultura = culturasCache.find(item => String(item.id) === String(button.dataset.edit));
        if (cultura) abrirCultura(cultura);
        return;
    }

    if (button?.dataset.delete) {
        const cultura = culturasCache.find(item => String(item.id) === String(button.dataset.delete));
        if (!cultura) return;

        if (!confirm(`Excluir o cultivo "${cultura.nome}"?`)) return;

        try {
            await cReq(
                `/api/propriedades/${propriedadeId}/culturas/${cultura.id}`,
                { method: 'DELETE', headers }
            );
            await carregarCulturas();
        } catch (error) {
            alert(error.message);
        }
        return;
    }

    if (row) {
        const cultura = culturasCache.find(item => String(item.id) === String(row.dataset.view));
        if (cultura) abrirEspecificacoes(cultura);
    }
});

(async () => {
    if (!propriedadeId) {
        avisarSemPropriedade('context-cultura');
        return;
    }

    try {
        if (!(await carregarContexto())) return;
        await carregarCatalogoCulturas();
        await carregarCulturas();
    } catch (error) {
        console.error(error);
    }
})();
