/* Integração direta dos ESP32 na tela original de sensores do GreenDay. */
const propriedadeId = obterPropriedadeId();
const baseApi = `/api/esp32/propriedades/${encodeURIComponent(propriedadeId || '')}`;
const $s = (selector) => document.querySelector(selector);
const escapeHtml = (value) => String(value ?? '').replace(/[&<>"']/g, (c) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
}[c]));

let dispositivos = [];
let sensores = [];
let ultimasLeituras = [];
let editandoId = null;
let carregando = false;

async function req(url, options = {}) {
    const resposta = await fetch(url, {
        cache: 'no-store',
        credentials: 'same-origin',
        ...options,
        headers: cabecalhosAutenticados({
            'Content-Type': 'application/json',
            ...(options.headers || {})
        })
    });

    if (resposta.status === 401 || resposta.status === 403) {
        window.location.assign('/login');
        throw new Error('Sua sessão expirou. Entre novamente.');
    }

    const corpo = resposta.status === 204 ? null : await resposta.json().catch(() => null);
    if (!resposta.ok) {
        throw new Error(corpo?.mensagem || corpo?.message || 'Não foi possível concluir a operação.');
    }
    return corpo;
}

function urlDispositivo(id, sufixo = '') {
    return `${baseApi}/dispositivos/${encodeURIComponent(id)}${sufixo}`;
}

function formatarData(valor) {
    if (!valor) return 'Aguardando primeira leitura';
    const data = new Date(valor);
    return Number.isNaN(data.getTime()) ? 'Data indisponível' : data.toLocaleString('pt-BR');
}

function valorOuTraco(valor, unidade = '') {
    if (valor === null || valor === undefined || valor === '') return '—';
    const numero = Number(valor);
    return Number.isFinite(numero) ? `${numero.toLocaleString('pt-BR', { maximumFractionDigits: 1 })} ${unidade}`.trim() : escapeHtml(valor);
}

function ipPrivadoValido(ip) {
    const partes = String(ip || '').split('.');
    if (partes.length !== 4 || partes.some(parte => !/^\d{1,3}$/.test(parte) || Number(parte) > 255)) return false;
    const [primeiro, segundo] = partes.map(Number);
    return primeiro === 10 || (primeiro === 172 && segundo >= 16 && segundo <= 31) || (primeiro === 192 && segundo === 168);
}

function obterResumo(id) {
    return ultimasLeituras.find(item => Number(item.esp32Id) === Number(id)) || {};
}

function definirStatusGeral() {
    const pill = $s('#iot-status');
    if (!pill) return;
    if (!dispositivos.length) {
        pill.textContent = 'Nenhum dispositivo';
        pill.classList.remove('iot-status-online');
        return;
    }
    const online = ultimasLeituras.filter(item => item.online).length;
    pill.textContent = `${online} de ${dispositivos.length} online`;
    pill.classList.toggle('iot-status-online', online > 0);
}

function renderDispositivos() {
    const alvo = $s('#lista-dispositivos');
    const contador = $s('#contador-dispositivos');
    if (!alvo) return;
    if (contador) contador.textContent = `${dispositivos.length} ${dispositivos.length === 1 ? 'dispositivo' : 'dispositivos'}`;

    if (!dispositivos.length) {
        alvo.innerHTML = `
            <div class="empty-state">
                <div class="empty-icon">📡</div>
                <h2>Nenhum ESP32 cadastrado</h2>
                <p>Cadastre o dispositivo que já possui os sensores físicos conectados.</p>
                <button class="btn-primary" type="button" id="btn-vazio-esp32">＋ Adicionar ESP32</button>
            </div>`;
        return;
    }

    alvo.innerHTML = dispositivos.map(dispositivo => {
        const leitura = obterResumo(dispositivo.id);
        const online = Boolean(leitura.online);
        const modo = leitura.modoOperacao || dispositivo.modoOperacao || '—';
        const bomba = leitura.bombaLigada ?? dispositivo.bombaLigada;
        const modoManual = String(modo).toUpperCase() === 'MANUAL';
        return `
            <article class="card iot-device-card">
                <div class="iot-device-head">
                    <div class="sensor-dot">📡</div>
                    <div class="iot-device-title">
                        <span class="eyebrow-page">DISPOSITIVO ESP32</span>
                        <h3>${escapeHtml(dispositivo.apelido || dispositivo.codigoDispositivo)}</h3>
                        <small>${escapeHtml(dispositivo.codigoDispositivo)}</small>
                    </div>
                    <span class="iot-state ${online ? 'is-online' : 'is-offline'}">${online ? '● ONLINE' : '○ OFFLINE'}</span>
                </div>
                <div class="iot-device-meta">
                    <span><small>ENDEREÇO IP</small><b>${escapeHtml(dispositivo.enderecoIp || 'Não informado')}</b></span>
                    <span><small>ÚLTIMA LEITURA VÁLIDA</small><b>${escapeHtml(formatarData(leitura.coletadoEm || dispositivo.ultimoContato))}</b></span>
                </div>
                <div class="iot-reading-grid">
                    <div><small>Umidade do solo</small><strong>${valorOuTraco(leitura.umidadeSolo, '%')}</strong></div>
                    <div><small>Umidade do ar</small><strong>${valorOuTraco(leitura.umidadeAr, '%')}</strong></div>
                    <div><small>Temperatura</small><strong>${valorOuTraco(leitura.temperatura, '°C')}</strong></div>
                </div>
                <div class="iot-control-state">
                    <span>Modo: <b>${escapeHtml(modo)}</b></span>
                    <span>Bomba: <b>${bomba === true ? 'Ligada' : bomba === false ? 'Desligada' : '—'}</b></span>
                </div>
                ${!online ? `<p class="iot-device-error">O ESP32 não respondeu${leitura.coletadoEm ? ` — última leitura válida em ${escapeHtml(formatarData(leitura.coletadoEm))}` : ''}. Os valores acima podem estar desatualizados. Confira se está ligado, se o IP está correto e se ambos estão na mesma rede.</p>`
                  : leitura.ultimoErroIoT ? `<p class="iot-device-error">${escapeHtml(leitura.ultimoErroIoT)}</p>` : ''}
                <div class="property-actions iot-actions">
                    <button type="button" class="btn-secondary" data-atualizar="${dispositivo.id}">↻ Atualizar</button>
                    <button type="button" class="btn-secondary" data-editar="${dispositivo.id}">Editar IP</button>
                    <button type="button" class="btn-secondary" data-modo="${dispositivo.id}" data-atual-modo="${escapeHtml(modo)}">${modoManual ? 'Ativar automático' : 'Ativar manual'}</button>
                    <button type="button" class="btn-primary" data-bomba="${dispositivo.id}" data-bomba-atual="${bomba === true ? '1' : '0'}" ${modoManual && online ? '' : 'disabled'}>${bomba === true ? 'Desligar bomba' : 'Ligar bomba'}</button>
                    <button type="button" class="btn-secondary btn-excluir-iot" data-excluir="${dispositivo.id}">Excluir</button>
                </div>
            </article>`;
    }).join('');
}

function renderSensores() {
    const alvo = $s('#lista-sensores-iot');
    const contador = $s('#contador-sensores-iot');
    if (contador) contador.textContent = `${sensores.length} ${sensores.length === 1 ? 'sensor' : 'sensores'}`;
    if (!alvo) return;

    if (!sensores.length) {
        alvo.innerHTML = `
            <div class="empty-state">
                <div class="empty-icon">🌱</div>
                <h2>Aguardando sensores</h2>
                <p>Assim que o ESP32 enviar as primeiras leituras, temperatura, umidade do ar e umidade do solo aparecerão automaticamente aqui.</p>
            </div>`;
        return;
    }

    alvo.innerHTML = sensores.map(sensor => `
        <article class="card sensor-card iot-sensor-card">
            <div class="sensor-dot">${sensor.tipo === 'TEMPERATURA' ? '🌡️' : sensor.tipo === 'UMIDADE_AR' ? '💧' : '🌱'}</div>
            <h3>${escapeHtml(sensor.nome)}</h3>
            <p><b>${escapeHtml(String(sensor.tipo || '').replaceAll('_', ' '))}</b> · ${escapeHtml(sensor.unidadeMedida || '—')}</p>
            <p>Dispositivo: <b>${escapeHtml(sensor.esp32Apelido || 'Não identificado')}</b></p>
            <div class="property-actions"><button type="button" class="btn-secondary" data-grafico="${sensor.id}">◷ Ver histórico</button></div>
        </article>`).join('');
}

async function carregar() {
    if (!propriedadeId || carregando) return;
    carregando = true;
    try {
        const [propriedade, lista, sensoresDaPropriedade, leituras] = await Promise.all([
            req(`/api/propriedades/${encodeURIComponent(propriedadeId)}`),
            req(baseApi),
            req(`${baseApi}/sensores`),
            req(`${baseApi}/monitoramento/ultimas`)
        ]);
        $s('#context-sensor').innerHTML = `🏡 Propriedade: <b>${escapeHtml(propriedade.nome)}</b> <a href="/propriedades">trocar</a>`;
        dispositivos = lista || [];
        sensores = sensoresDaPropriedade || [];
        ultimasLeituras = leituras || [];
        renderDispositivos();
        renderSensores();
        definirStatusGeral();
    } catch (erro) {
        console.error(erro);
        if ($s('#lista-dispositivos')) {
            $s('#lista-dispositivos').innerHTML = `<div class="empty-state"><h3>Não foi possível carregar o monitoramento</h3><p>${escapeHtml(erro.message)}</p></div>`;
        }
    } finally {
        carregando = false;
    }
}

function abrirModal(dispositivo = null) {
    editandoId = dispositivo?.id ?? null;
    $s('#form-esp32')?.reset();
    $s('#modal-esp32-titulo').textContent = dispositivo ? 'Editar ESP32' : 'Adicionar ESP32';
    $s('#esp32-apelido').value = dispositivo?.apelido || '';
    $s('#esp32-codigo').value = dispositivo?.codigoDispositivo || '';
    $s('#esp32-ip').value = dispositivo?.enderecoIp || '';
    $s('#esp32-codigo').disabled = Boolean(dispositivo);
    const seletor = $s('#esp32-descobertos');
    if (seletor) { seletor.classList.add('hidden'); seletor.innerHTML = ''; }
    $s('#modal-esp32')?.classList.remove('hidden');
}

function fecharModal(id) {
    $s(`#${id}`)?.classList.add('hidden');
}

async function atualizarDispositivo(id) {
    const botao = document.querySelector(`[data-atualizar="${id}"]`);
    if (botao) { botao.disabled = true; botao.textContent = 'Consultando...'; }
    try {
        const resposta = await req(urlDispositivo(id, '/atualizar'), { method: 'POST' });
        await carregar();
        alert(resposta?.online ? 'ESP32 ativo e respondendo.'
            : (resposta?.erro || 'O ESP32 ainda não respondeu. Ligue-o na mesma rede do servidor.'));
    } catch (erro) {
        alert(erro.message);
    } finally {
        if (botao) { botao.disabled = false; botao.textContent = '↻ Atualizar'; }
    }
}

async function excluirDispositivo(id) {
    const dispositivo = dispositivos.find(item => Number(item.id) === Number(id));
    const nome = dispositivo?.apelido || dispositivo?.codigoDispositivo || 'este dispositivo';
    if (!confirm(`Excluir o ESP32 "${nome}"? O histórico de leituras dele também será removido.`)) return;
    try {
        await req(urlDispositivo(id), { method: 'DELETE' });
        await carregar();
        alert(`ESP32 "${nome}" excluído.`);
    } catch (erro) {
        alert(erro.message);
    }
}

async function alterarModo(id, modoAtual) {
    const novoModo = String(modoAtual).toUpperCase() === 'MANUAL' ? 'AUTOMATICO' : 'MANUAL';
    try {
        const resposta = await req(urlDispositivo(id, '/controle/modo'), {
            method: 'POST', body: JSON.stringify({ modo: novoModo })
        });
        if (!resposta.online) throw new Error(resposta.erro || 'O ESP32 não respondeu.');
        if (resposta.dados?.aceito === false) throw new Error(resposta.mensagem || 'O ESP32 recusou o comando.');
        await req(urlDispositivo(id, '/atualizar'), { method: 'POST' });
        await carregar();
    } catch (erro) {
        alert(erro.message);
    }
}

async function acionarBomba(id, bombaAtual) {
    const leitura = obterResumo(id);
    if (String(leitura.modoOperacao || '').toUpperCase() !== 'MANUAL') {
        alert('Para controlar a bomba manualmente, primeiro ative o modo MANUAL.');
        return;
    }
    try {
        const resposta = await req(urlDispositivo(id, '/controle/bomba'), {
            method: 'POST', body: JSON.stringify({ ligar: bombaAtual !== '1' })
        });
        if (!resposta.online) throw new Error(resposta.erro || 'O ESP32 não respondeu.');
        if (resposta.dados?.aceito === false) throw new Error(resposta.mensagem || 'O ESP32 recusou o comando.');
        await req(urlDispositivo(id, '/atualizar'), { method: 'POST' });
        await carregar();
    } catch (erro) {
        alert(erro.message);
    }
}

async function abrirGrafico(sensorId) {
    $s('#titulo-grafico-sensor').textContent = 'Histórico das últimas 24 horas';
    $s('#conteudo-grafico-sensor').textContent = 'Carregando histórico...';
    $s('#modal-grafico-sensor')?.classList.remove('hidden');
    try {
        const grafico = await req(`/api/esp32/propriedades/${encodeURIComponent(propriedadeId)}/sensores/${encodeURIComponent(sensorId)}/grafico?horas=24`);
        const pontos = (grafico.pontos || []).filter(p => Number.isFinite(Number(p.valor)));
        if (!pontos.length) {
            $s('#conteudo-grafico-sensor').innerHTML = '<div class="iot-chart-empty">Ainda não existem leituras para este sensor.</div>';
            return;
        }
        const width = 760, height = 240, margin = 32;
        const values = pontos.map(p => Number(p.valor));
        const min = Math.min(...values), max = Math.max(...values), range = Math.max(max - min, 0.0001);
        const points = values.map((value, index) => {
            const x = margin + index / Math.max(values.length - 1, 1) * (width - margin * 2);
            const y = height - margin - (value - min) / range * (height - margin * 2);
            return `${x.toFixed(1)},${y.toFixed(1)}`;
        }).join(' ');
        const latest = values[values.length - 1];
        $s('#titulo-grafico-sensor').textContent = `${grafico.sensorNome || 'Sensor'} · ${grafico.unidadeMedida || ''}`;
        $s('#conteudo-grafico-sensor').innerHTML = `
            <div class="iot-chart-heading"><b>${escapeHtml(grafico.sensorNome || 'Sensor')}</b><span>Fonte: ${escapeHtml(grafico.fonte || 'ESP32')}</span></div>
            <svg class="iot-svg-chart" viewBox="0 0 ${width} ${height}" role="img" aria-label="Histórico de leituras do sensor">
                <line x1="${margin}" y1="${margin}" x2="${width-margin}" y2="${margin}" />
                <line x1="${margin}" y1="${height-margin}" x2="${width-margin}" y2="${height-margin}" />
                <polyline points="${points}" />
            </svg>
            <div class="iot-chart-foot"><span>Mín. ${min.toLocaleString('pt-BR')}</span><strong>Atual ${latest.toLocaleString('pt-BR')} ${escapeHtml(grafico.unidadeMedida || '')}</strong><span>Máx. ${max.toLocaleString('pt-BR')}</span></div>
            <p class="iot-chart-caption">${pontos.length} pontos registrados nas últimas 24 horas.</p>`;
    } catch (erro) {
        $s('#conteudo-grafico-sensor').innerHTML = `<div class="iot-chart-empty">${escapeHtml(erro.message)}</div>`;
    }
}

async function procurarEsp32() {
    const botao = $s('#btn-procurar-esp32');
    botao.disabled = true;
    botao.textContent = 'Procurando na rede...';
    try {
        const achados = await req('/api/esp32/descobrir');
        const seletor = $s('#esp32-descobertos');
        if (!achados.length) {
            seletor.classList.add('hidden');
            alert('Nenhum ESP32 encontrado. Verifique se ele está ligado, no mesmo Wi-Fi do computador e com o token correto no firmware.');
            return;
        }
        seletor.innerHTML = `<option value="">${achados.length} dispositivo(s) encontrado(s) — escolha:</option>` +
            achados.map(item => `<option value="${escapeHtml(item.ip)}" data-nome="${escapeHtml(item.dispositivo)}">${escapeHtml(item.dispositivo)} — ${escapeHtml(item.ip)}</option>`).join('');
        seletor.classList.remove('hidden');
        if (achados.length === 1) preencherDescoberta(achados[0].ip, seletor);
    } catch (erro) {
        alert(erro.message);
    } finally {
        botao.disabled = false;
        botao.textContent = '🔍 Procurar ESP32 na rede';
    }
}

function preencherDescoberta(ip, seletor) {
    $s('#esp32-ip').value = ip;
    const opcao = seletor?.selectedOptions?.[0];
    const nome = opcao?.dataset.nome;
    if (!$s('#esp32-apelido').value.trim() && nome) $s('#esp32-apelido').value = nome;
}

$s('#btn-procurar-esp32')?.addEventListener('click', procurarEsp32);
$s('#esp32-descobertos')?.addEventListener('change', event => {
    if (event.target.value) preencherDescoberta(event.target.value, event.target);
});

$s('#btn-novo-esp32')?.addEventListener('click', () => abrirModal());
$s('#btn-vazio-esp32')?.addEventListener('click', () => abrirModal());
$s('#form-esp32')?.addEventListener('submit', async event => {
    event.preventDefault();
    if (!propriedadeId) {
        avisarSemPropriedade('context-sensor');
        alert('Escolha uma propriedade antes de cadastrar o ESP32.');
        return;
    }
    const dados = {
        apelido: $s('#esp32-apelido').value.trim(),
        codigoDispositivo: $s('#esp32-codigo').value.trim(),
        enderecoIp: $s('#esp32-ip').value.trim()
    };
    if (!ipPrivadoValido(dados.enderecoIp)) {
        alert('Informe um endereço IPv4 privado válido, como 192.168.1.50.');
        return;
    }
    try {
        const url = editandoId ? urlDispositivo(editandoId) : `${baseApi}/registrar`;
        const salvo = await req(url, { method: editandoId ? 'PUT' : 'POST', body: JSON.stringify(dados) });
        fecharModal('modal-esp32');
        await carregar();
        if (salvo?.online) {
            alert('ESP32 salvo e reconhecido na rede. As leituras começarão em instantes.');
        } else {
            alert('ESP32 salvo no sistema. ' + (salvo?.ultimoErroIoT
                || 'Ele será reconhecido automaticamente quando for ligado na mesma rede.'));
        }
    } catch (erro) {
        alert(erro.message);
    }
});

document.querySelectorAll('[data-close]').forEach(botao => {
    botao.addEventListener('click', () => fecharModal(botao.dataset.close));
});
document.querySelectorAll('.modal-backdrop').forEach(modal => {
    modal.addEventListener('click', event => {
        if (event.target === modal) fecharModal(modal.id);
    });
});

$s('#lista-dispositivos')?.addEventListener('click', event => {
    const botao = event.target.closest('button');
    if (!botao) return;
    if (botao.dataset.atualizar) atualizarDispositivo(botao.dataset.atualizar);
    if (botao.dataset.excluir) excluirDispositivo(botao.dataset.excluir);
    if (botao.dataset.editar) {
        const dispositivo = dispositivos.find(item => Number(item.id) === Number(botao.dataset.editar));
        if (dispositivo) abrirModal(dispositivo);
    }
    if (botao.dataset.modo) alterarModo(botao.dataset.modo, botao.dataset.atualModo);
    if (botao.dataset.bomba) acionarBomba(botao.dataset.bomba, botao.dataset.bombaAtual);
});

$s('#lista-sensores-iot')?.addEventListener('click', event => {
    const botao = event.target.closest('button[data-grafico]');
    if (botao) abrirGrafico(botao.dataset.grafico);
});

if (propriedadeId) {
    carregar();
    window.setInterval(carregar, 5000);
} else {
    avisarSemPropriedade('context-sensor');
}
