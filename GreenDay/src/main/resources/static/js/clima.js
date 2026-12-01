/*
 * Módulo de clima da fazenda ativa.
 *
 * Responsabilidades:
 * 1. identificar a propriedade pela URL;
 * 2. consultar o backend do GreenDay, nunca o Open-Meteo diretamente;
 * 3. exibir clima atual e histórico da propriedade correta;
 * 4. informar claramente quando a localização ou o serviço externo não estiverem
 *    disponíveis;
 * 5. permitir atualização manual sem perder o contexto da fazenda.
 */

const propriedadeId = obterPropriedadeId();
const headers = cabecalhosAutenticados({
    'Content-Type': 'application/json'
});

const escapeHtmlClima = (value) => String(value ?? '').replace(/[&<>"']/g, (caractere) => ({
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#39;'
}[caractere]));

function formatarNumero(valor, casas = 1, sufixo = '') {
    if (valor === null || valor === undefined || !Number.isFinite(Number(valor))) {
        return '—';
    }

    return `${Number(valor).toFixed(casas)}${sufixo}`;
}

function formatarDataHora(valor) {
    if (!valor) {
        return '—';
    }

    const data = new Date(valor);
    if (Number.isNaN(data.getTime())) {
        return valor;
    }

    return data.toLocaleString('pt-BR');
}

/**
 * Renderiza uma mensagem de erro específica da tela, em vez de deixar a API
 * simplesmente falhar silenciosamente.
 */
function mostrarErroClima(mensagem) {
    const alvo = document.getElementById('clima-atual');

    if (!alvo) {
        return;
    }

    alvo.innerHTML = `
        <div class="empty-state">
            <h3>Clima temporariamente indisponível</h3>
            <p>${escapeHtmlClima(mensagem)}</p>
            <button class="btn-secondary" type="button" id="btn-recarregar-clima">
                Tentar novamente
            </button>
        </div>
    `;

    document.getElementById('btn-recarregar-clima')?.addEventListener('click', carregarClima);
}

/**
 * Gráfico de temperatura das últimas 12 coletas meteorológicas.
 * A escala é relativa ao mínimo e máximo da própria série, para que
 * variações modestas fiquem visíveis; os valores exatos ficam no tooltip.
 */
function renderizarGraficoClima(historico) {
    const alvo = document.getElementById('grafico-clima');
    const legenda = document.getElementById('grafico-clima-legenda');
    if (!alvo) return;

    const coletas = (Array.isArray(historico) ? historico : [])
        .filter(c => c?.temperaturaCelsius != null && c?.coletadoEm)
        .slice(0, 12)
        .reverse();

    if (!coletas.length) {
        alvo.innerHTML = '';
        if (legenda) legenda.textContent = 'Sem histórico climático suficiente para o gráfico';
        return;
    }

    const temperaturas = coletas.map(c => Number(c.temperaturaCelsius));
    const minimo = Math.min(...temperaturas);
    const maximo = Math.max(...temperaturas);
    const amplitude = Math.max(maximo - minimo, 0.1);

    alvo.innerHTML = coletas.map(coleta => {
        const temperatura = Number(coleta.temperaturaCelsius);
        const altura = Math.max(8, Math.round((temperatura - minimo) / amplitude * 100));
        const data = new Date(coleta.coletadoEm);
        const rotulo = Number.isNaN(data.getTime())
            ? '—'
            : data.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });
        const titulo = `${data.toLocaleString('pt-BR')} • ${temperatura.toFixed(1)} °C` +
            (coleta.umidadeRelativa != null ? ` • umidade ${Number(coleta.umidadeRelativa).toFixed(0)}%` : '') +
            (coleta.precipitacaoMm != null ? ` • chuva ${Number(coleta.precipitacaoMm).toFixed(1)} mm` : '');

        return `<div class="chart-col" title="${escapeHtmlClima(titulo)}"><i style="height:${altura}%" class="graf-clima"></i><span>${escapeHtmlClima(rotulo)}</span></div>`;
    }).join('');

    if (legenda) {
        legenda.textContent = `${coletas.length} coleta(s) • mínima ${minimo.toFixed(1)} °C • máxima ${maximo.toFixed(1)} °C`;
    }
}

/**
 * Carrega exclusivamente o clima da propriedade indicada pela URL.
 *
 * O uso do ID na URL é proposital: quando o usuário troca de fazenda, a nova
 * página recebe outro ID e nenhuma variável climática da propriedade anterior
 * é reutilizada pelo JavaScript.
 */
async function carregarClima() {
    if (!propriedadeId) {
        avisarSemPropriedade('clima-atual');
        return;
    }

    try {
        const atualResponse = await fetch(
            `/api/propriedades/${encodeURIComponent(propriedadeId)}/clima/atual`,
            {
                headers,
                cache: 'no-store'
            }
        );

        if (atualResponse.status === 401 || atualResponse.status === 403) {
            window.location.href = '/propriedades';
            return;
        }

        if (atualResponse.status === 404) {
            mostrarErroClima(
                'Ainda não existe uma leitura climática válida para esta fazenda. Confira o CEP e a localização da propriedade.'
            );
        } else if (!atualResponse.ok) {
            mostrarErroClima('Não foi possível consultar o clima desta propriedade agora.');
        } else {
            const atual = await atualResponse.json();
            document.getElementById('clima-atual').innerHTML = `
                <p>
                    <strong>${escapeHtmlClima(atual.descricao || 'Condições atuais')}</strong>
                    • ${formatarNumero(atual.temperaturaCelsius, 1, '°C')}
                </p>
                <p>
                    Sensação: ${formatarNumero(atual.temperaturaAparenteCelsius, 1, '°C')}
                    · Umidade do ar: ${formatarNumero(atual.umidadeRelativa, 0, '%')}
                    · Chuva: ${formatarNumero(atual.precipitacaoMm, 1, ' mm')}
                </p>
                <p>
                    Vento: ${formatarNumero(atual.velocidadeVentoKmh, 1, ' km/h')}
                    · Nebulosidade: ${formatarNumero(atual.coberturaNuvensPercentual, 0, '%')}
                </p>
                <small>Última coleta: ${escapeHtmlClima(formatarDataHora(atual.coletadoEm))}</small>
            `;
        }

        const historicoResponse = await fetch(
            `/api/propriedades/${encodeURIComponent(propriedadeId)}/clima/historico`,
            {
                headers,
                cache: 'no-store'
            }
        );

        if (historicoResponse.status === 401 || historicoResponse.status === 403) {
            window.location.href = '/propriedades';
            return;
        }

        const historico = historicoResponse.ok
            ? await historicoResponse.json()
            : [];

        renderizarGraficoClima(historico);

        const listaHistorico = document.getElementById('lista-clima-historico');
        if (!listaHistorico) {
            return;
        }

        listaHistorico.innerHTML = Array.isArray(historico) && historico.length
            ? historico.map((climaHistorico) => `
                <li>
                    ${escapeHtmlClima(formatarDataHora(climaHistorico.coletadoEm))}:
                    ${formatarNumero(climaHistorico.temperaturaCelsius, 1, '°C')},
                    umidade ${formatarNumero(climaHistorico.umidadeRelativa, 0, '%')},
                    chuva ${formatarNumero(climaHistorico.precipitacaoMm, 1, ' mm')}
                </li>
            `).join('')
            : '<li>Nenhum histórico climático válido encontrado para esta fazenda.</li>';
    } catch (error) {
        console.error('Erro ao carregar clima da propriedade:', error);
        mostrarErroClima('A comunicação com o GreenDay falhou. Tente novamente em alguns segundos.');
    }
}

document.getElementById('btn-atualizar-clima')?.addEventListener('click', async () => {
    if (!propriedadeId) {
        return;
    }

    const botao = document.getElementById('btn-atualizar-clima');
    const textoOriginal = botao?.textContent;

    try {
        if (botao) {
            botao.disabled = true;
            botao.textContent = 'Atualizando...';
        }

        const response = await fetch(
            `/api/propriedades/${encodeURIComponent(propriedadeId)}/clima/atualizar`,
            {
                method: 'POST',
                headers,
                cache: 'no-store'
            }
        );

        if (!response.ok) {
            throw new Error('Não foi possível atualizar o clima desta propriedade.');
        }

        await carregarClima();
    } catch (error) {
        mostrarErroClima(error.message);
    } finally {
        if (botao) {
            botao.disabled = false;
            botao.textContent = textoOriginal || 'Atualizar clima';
        }
    }
});

carregarClima();

// O cache meteorológico do backend dura dez minutos. A tela consulta no mesmo
// intervalo para buscar novas informações sem sobrecarregar a API externa.
setInterval(carregarClima, 600000);
