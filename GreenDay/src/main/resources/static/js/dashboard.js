/*
 * Dashboard da propriedade selecionada.
 *
 * Esta página reúne informações operacionais da fazenda ativa. O ID da propriedade
 * sempre vem da URL e é enviado ao backend em todas as consultas para garantir
 * que os dados exibidos pertençam ao contexto atualmente selecionado.
 */

const propriedadeId = obterPropriedadeId();
const headers = cabecalhosAutenticados();

const numero = (valor) => {
    const convertido = Number(valor);
    return Number.isFinite(convertido) ? convertido : 0;
};

function atualizarRelogio() {
    const elemento = document.getElementById('relogio-dashboard');

    if (elemento) {
        elemento.textContent = new Intl.DateTimeFormat('pt-BR', {
            dateStyle: 'medium',
            timeStyle: 'medium'
        }).format(new Date());
    }
}

atualizarRelogio();
setInterval(atualizarRelogio, 1000);

/** Exibe o primeiro nome do usuário autenticado no cabeçalho. */
async function carregarCliente() {
    try {
        const resposta = await fetch('/api/auth/me', {
            headers,
            cache: 'no-store'
        });

        if (!resposta.ok) {
            return;
        }

        const usuario = await resposta.json();
        const nomeElemento = document.getElementById('nome-cliente');

        if (nomeElemento) {
            nomeElemento.textContent = (usuario.nome || 'produtor').split(' ')[0];
        }
    } catch (erro) {
        console.debug('Cliente não identificado:', erro);
    }
}

/**
 * Carrega o clima do dashboard.
 *
 * O resumo da propriedade já pode trazer uma leitura climática. Caso ele não
 * tenha, fazemos uma segunda consulta específica ao endpoint de clima. Essa
 * abordagem permite que uma falha meteorológica não impeça o restante do
 * dashboard de ser exibido.
 */
async function carregarClimaAoVivo(id, resumo) {
    const alvo = document.getElementById('clima-resumo');
    const detalhes = document.getElementById('clima-detalhes');

    try {
        let clima = resumo?.climaAtual;

        if (!clima) {
            const resposta = await fetch(
                `/api/propriedades/${encodeURIComponent(id)}/clima/atual`,
                {
                    headers,
                    cache: 'no-store'
                }
            );

            if (resposta.status === 401 || resposta.status === 403) {
                window.location.href = '/propriedades';
                return;
            }

            if (resposta.ok) {
                clima = await resposta.json();
            }
        }

        if (!clima) {
            if (alvo) {
                alvo.textContent = 'Clima indisponível';
            }

            if (detalhes) {
                detalhes.textContent =
                    'Confira o CEP e as coordenadas da localização desta fazenda.';
            }

            return;
        }

        const temperatura = clima.temperaturaCelsius != null
            ? `${Number(clima.temperaturaCelsius).toFixed(1)}°C`
            : 'Temperatura indisponível';

        if (alvo) {
            alvo.textContent = `${temperatura} • ${clima.descricao || 'Condições atuais'}`;
        }

        const umidadeAr = document.getElementById('umidade-ar-dashboard');
        const origemAr = document.getElementById('umidade-ar-origem');

        // A leitura do DHT11 (sensor local) é mais exata que a API externa:
        // ela representa o ar dentro da propriedade, medido agora pelo ESP32.
        if (umidadeAr) {
            if (resumo?.umidadeArAtual != null) {
                umidadeAr.textContent = `${Number(resumo.umidadeArAtual).toFixed(0)}%`;
            } else if (clima.umidadeRelativa != null) {
                umidadeAr.textContent = `${Number(clima.umidadeRelativa).toFixed(0)}%`;
            } else {
                umidadeAr.textContent = '—';
            }
        }

        if (origemAr) {
            origemAr.textContent = resumo?.umidadeArAtual != null
                ? 'Sensor local (DHT11 do ESP32)'
                : 'Umidade relativa do ar no local da fazenda';
        }

        if (detalhes) {
            const partes = [];

            if (resumo?.temperaturaAtual != null) {
                partes.push(`Sensor local: ${Number(resumo.temperaturaAtual).toFixed(1)} °C`);
            }

            const chuva = clima.precipitacaoMm != null
                ? `Chuva ${Number(clima.precipitacaoMm).toFixed(1)} mm`
                : 'Chuva sem dado';
            const umidade = clima.umidadeRelativa != null
                ? `Umidade do ar ${Number(clima.umidadeRelativa).toFixed(0)}%`
                : 'Umidade do ar sem dado';
            const vento = clima.velocidadeVentoKmh != null
                ? `Vento ${Number(clima.velocidadeVentoKmh).toFixed(1)} km/h`
                : 'Vento sem dado';

            partes.push(chuva, umidade, vento);
            detalhes.textContent = partes.join(' • ');
        }
    } catch (erro) {
        console.error('Erro ao atualizar clima do dashboard:', erro);

        if (alvo) {
            alvo.textContent = 'Clima indisponível';
        }

        if (detalhes) {
            detalhes.textContent = 'A API meteorológica não respondeu agora.';
        }
    }
}

/** Renderiza as culturas sugeridas para a UF da fazenda ativa. */
function renderizarRecomendacoesRegionais(resumo) {
    const alvo = document.getElementById('lista-recomendacoes-regionais');
    const indicador = document.getElementById('recomendacoes-uf');

    if (!alvo) {
        return;
    }

    const lista = Array.isArray(resumo?.culturasRecomendadasRegiao)
        ? resumo.culturasRecomendadasRegiao
        : [];

    if (indicador) {
        indicador.textContent = resumo?.uf
            ? `UF ${resumo.uf}`
            : 'Localidade não informada';
    }

    alvo.innerHTML = lista.length
        ? lista.slice(0, 12).map((cultura) => `
            <article class="recommendation-card">
                <strong>${escapeHtmlDashboard(cultura.nome)}</strong>
                ${cultura.categoria
                    ? `<small>${escapeHtmlDashboard(cultura.categoria)}</small>`
                    : ''}
                ${cultura.temperaturaIdealMinC != null
                    ? `<span>${cultura.temperaturaIdealMinC}–${cultura.temperaturaIdealMaxC} °C</span>`
                    : ''}
                ${cultura.aguaCicloMinMm != null
                    ? `<span>${cultura.aguaCicloMinMm}–${cultura.aguaCicloMaxMm} ${escapeHtmlDashboard(cultura.unidadeAguaReferencia || 'mm')}</span>`
                    : ''}
                ${temperaturaAtualDaCultura(cultura, resumo.climaAtual)}
            </article>
        `).join('')
        : `
            <div class="empty-state">
                <h3>Catálogo regional indisponível</h3>
                <p>Cadastre uma UF válida na propriedade para receber opções de cultivo contextualizadas.</p>
            </div>
        `;
}

function temperaturaAtualDaCultura(cultura, clima) {
    const atual = Number(clima?.temperaturaCelsius);
    const min = Number(cultura?.temperaturaIdealMinC);
    const max = Number(cultura?.temperaturaIdealMaxC);

    if (![atual, min, max].every(Number.isFinite)) {
        return '';
    }

    if (atual < min) {
        return '<small>Temperatura atual abaixo da faixa de referência</small>';
    }

    if (atual > max) {
        return '<small>Temperatura atual acima da faixa de referência</small>';
    }

    return '<small>Temperatura atual dentro da faixa de referência</small>';
}

function escapeHtmlDashboard(valor) {
    return String(valor ?? '').replace(/[&<>"']/g, (caractere) => ({
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
    }[caractere]));
}

/**
 * Renderiza o gráfico de sete dias com as leituras reais da propriedade.
 * Cada barra representa a média de umidade do solo do dia; o valor exato e a
 * quantidade de leituras coletadas ficam no rótulo interativo e na legenda.
 */
function renderizarGraficoSemanal(resumo) {
    const alvo = document.getElementById('grafico-semana');
    const legenda = document.getElementById('grafico-legenda');

    if (!alvo) {
        return;
    }

    const serie = Array.isArray(resumo?.graficoSemana) ? resumo.graficoSemana : [];
    let totalLeituras = 0;
    let diasComMedia = 0;

    alvo.innerHTML = serie.map((ponto) => {
        const media = Number(ponto.media);
        const temMedia = Number.isFinite(media) && ponto.media != null;
        const altura = temMedia ? Math.max(4, Math.min(100, media)) : 2;
        const dia = escapeHtmlDashboard(ponto.dia || '');

        if (temMedia) {
            diasComMedia += 1;
        }

        totalLeituras += Number(ponto.leituras) || 0;

        const titulo = temMedia
            ? `${dia}: média de ${media.toFixed(1)}% de umidade do solo • ${ponto.leituras} leitura(s)`
            : `${dia}: sem leituras de umidade do solo • ${ponto.leituras} leitura(s)`;

        return `<div class="chart-col" title="${escapeHtmlDashboard(titulo)}"><i style="height:${altura}%"></i><span>${dia}</span></div>`;
    }).join('');

    if (legenda) {
        legenda.textContent = serie.length && diasComMedia
            ? `Média diária de umidade do solo • ${totalLeituras} leitura(s) coletada(s) na semana`
            : 'Nenhuma leitura de umidade do solo nos últimos 7 dias';
    }
}

/** Garante que todos os atalhos carreguem o ID da fazenda atual. */
function prepararAcoesRapidas() {
    document.querySelectorAll('[data-farm-feature]').forEach((link) => {
        if (!propriedadeId) {
            link.setAttribute('href', '/propriedades');
            return;
        }

        const url = new URL(link.getAttribute('href'), window.location.origin);
        url.searchParams.set('propriedadeId', propriedadeId);
        link.setAttribute('href', `${url.pathname}${url.search}`);
    });
}

function climaTimestamp(clima) {
    if (!clima?.coletadoEm) {
        return null;
    }

    const data = new Date(clima.coletadoEm);
    if (Number.isNaN(data.getTime())) {
        return null;
    }

    return `Última coleta: ${data.toLocaleString('pt-BR')}`;
}

/**
 * Carrega o resumo completo da propriedade.
 *
 * Se a API informar que a propriedade não pode ser acessada, o usuário volta
 * para a seleção de fazendas, mantendo a regra de contexto do GreenDay.
 */
async function carregarDashboard() {
    const id = propriedadeId;
    const cards = document.getElementById('cards-resumo');

    if (!cards) {
        return;
    }

    if (!id) {
        cards.innerHTML = `
            <div class="empty-state">
                <div class="empty-icon">🏡</div>
                <h3>Escolha uma propriedade</h3>
                <p>Depois disso, o GreenDay passa a centralizar todos os dados da sua fazenda.</p>
                <a class="btn-link" href="/propriedades">Escolher propriedade →</a>
            </div>
        `;
        return;
    }

    try {
        const resposta = await fetch(
            `/api/propriedades/${encodeURIComponent(id)}/dashboard`,
            {
                headers,
                cache: 'no-store'
            }
        );

        if (resposta.status === 401 || resposta.status === 403) {
            window.location.href = '/propriedades';
            return;
        }

        if (!resposta.ok) {
            throw new Error('Não foi possível carregar os dados da fazenda.');
        }

        const resumo = await resposta.json();

        renderizarRecomendacoesRegionais(resumo);
        renderizarGraficoSemanal(resumo);

        const nomePropriedade = document.getElementById('nome-propriedade');
        if (nomePropriedade) {
            nomePropriedade.textContent = resumo.propriedade || 'Propriedade ativa';
        }

        const localPropriedade = document.getElementById('local-propriedade');
        if (localPropriedade) {
            localPropriedade.textContent = resumo.cidade
                ? `${resumo.cidade}${resumo.uf ? ` · ${resumo.uf}` : ''}`
                : (resumo.uf || 'Localidade da fazenda');
        }

        const subtitulo = document.getElementById('subtitulo-dashboard');
        if (subtitulo) {
            subtitulo.textContent =
                `Acompanhe em tempo real o que está acontecendo em ${resumo.propriedade || 'sua propriedade'}.`;
        }

        cards.innerHTML = `
            <div class="card live-card">
                <h3>🌱 Culturas</h3>
                <p>${numero(resumo.totalCulturas)}</p>
                <small>Cadastros ativos</small>
            </div>
            <div class="card live-card">
                <h3>📡 Sensores</h3>
                <p>${numero(resumo.totalSensores)}</p>
                <small>Monitoramento contínuo</small>
            </div>
            <div class="card live-card">
                <h3>⚠ Alertas não lidos</h3>
                <p>${numero(resumo.alertasNaoLidos)}</p>
                <small>Verificados agora</small>
            </div>
            <div class="card live-card">
                <h3>💧 Irrigações</h3>
                <p>${numero(resumo.totalIrrigacoes)}</p>
                <small>Registros da propriedade</small>
            </div>
        `;

        const umidadeSoloEl = document.getElementById('umidade-solo-dashboard');
        const umidadeSoloStatus = document.getElementById('umidade-solo-status');

        if (umidadeSoloEl) {
            umidadeSoloEl.textContent = resumo.umidadeSoloAtual != null
                ? `${resumo.umidadeSoloAtual}%`
                : '—';
        }

        if (umidadeSoloStatus) {
            if (resumo.umidadeSoloAtual == null) {
                umidadeSoloStatus.textContent = 'Sem leitura do sensor';
            } else if (resumo.umidadeSoloColetadaEm) {
                const coleta = new Date(resumo.umidadeSoloColetadaEm);
                umidadeSoloStatus.textContent = Number.isNaN(coleta.getTime())
                    ? 'Última leitura disponível'
                    : `Sensor local • ${coleta.toLocaleString('pt-BR')}`;
            } else {
                umidadeSoloStatus.textContent = 'Última leitura disponível';
            }
        }

        const alertasResposta = await fetch(
            `/api/propriedades/${encodeURIComponent(id)}/alertas/nao-lidos`,
            {
                headers,
                cache: 'no-store'
            }
        );

        const alertas = alertasResposta.ok
            ? await alertasResposta.json()
            : [];

        const listaAlertas = document.getElementById('lista-alertas');
        if (listaAlertas) {
            listaAlertas.innerHTML = Array.isArray(alertas) && alertas.length
                ? alertas.slice(0, 5).map((alerta) => `
                    <li>
                        <b>${escapeHtmlDashboard(alerta.severidade || 'INFO')}</b>
                        • ${escapeHtmlDashboard(alerta.mensagem || 'Novo alerta')}
                    </li>
                `).join('')
                : '<li>✓ Nenhum alerta pendente. Tudo sob controle.</li>';
        }

        const alertasNaoLidos = numero(resumo.alertasNaoLidos);
        const sensores = numero(resumo.totalSensores);
        const irrigacoes = numero(resumo.totalIrrigacoes);
        const saude = Math.max(
            45,
            Math.min(100, 100 - alertasNaoLidos * 8 + (sensores ? 3 : 0) + (irrigacoes ? 2 : 0))
        );

        const healthValue = document.getElementById('health-value');
        const healthLabel = document.getElementById('health-label');

        if (healthValue) {
            healthValue.textContent = `${saude}%`;
        }

        if (healthLabel) {
            healthLabel.textContent = saude >= 85
                ? 'Excelente'
                : saude >= 70
                    ? 'Estável'
                    : 'Atenção';
        }

        document.getElementById('health-sensors')?.replaceChildren(
            document.createTextNode(`✓ ${sensores} sensor(es) detectados`)
        );
        document.getElementById('health-irrigation')?.replaceChildren(
            document.createTextNode(`✓ ${irrigacoes} irrigação(ões) monitorada(s)`)
        );
        document.getElementById('health-alerts')?.replaceChildren(
            document.createTextNode(
                alertasNaoLidos
                    ? `⚠ ${alertasNaoLidos} alerta(s) precisam de atenção`
                    : '✓ Sem alertas pendentes'
            )
        );

        await carregarClimaAoVivo(id, resumo);

        const ultimaAtualizacao = document.getElementById('ultima-atualizacao');
        if (ultimaAtualizacao) {
            ultimaAtualizacao.textContent =
                climaTimestamp(resumo?.climaAtual) || 'Dados sincronizados';
        }
    } catch (erro) {
        console.error('Erro ao carregar dashboard:', erro);

        const status = document.getElementById('sync-status');
        if (status) {
            status.textContent = 'Reconectando...';
        }

        cards.innerHTML = `
            <div class="empty-state">
                <h3>Reconectando aos dados</h3>
                <p>Vamos tentar novamente automaticamente.</p>
            </div>
        `;
    }
}

prepararAcoesRapidas();
carregarCliente();
carregarDashboard();

// O dashboard é atualizado em dez segundos. O clima, internamente, utiliza
// o cache de dez minutos definido no backend para evitar excesso de chamadas externas.
setInterval(carregarDashboard, 10000);
