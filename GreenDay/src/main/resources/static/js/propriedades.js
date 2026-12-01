/*
 * Gerencia a seleção, cadastro, edição, exclusão e localização das propriedades do usuário.
 */

const API_PROPRIEDADES = '/api/propriedades';
let propriedadesCache = [];

const $ = (selector) => document.querySelector(selector);

const escapeHtml = (value) => String(value ?? '').replace(
    /[&<>"']/g,
    (character) => ({
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
    }[character])
);

function showToast(message, type = 'success') {
    const toast = $('#toast');
    if (!toast) return;

    toast.textContent = message;
    toast.className = `toast ${type}`;
    setTimeout(() => toast.className = 'toast hidden', 3200);
}

function headersJson() {
    return cabecalhosAutenticados({ 'Content-Type': 'application/json' });
}

async function request(url, options = {}) {
    const response = await fetch(url, options);

    if (!response.ok) {
        let message = 'Não foi possível concluir a operação.';

        try {
            const body = await response.json();
            message = body.mensagem || body.message || message;
        } catch {
            // O backend pode retornar uma resposta sem JSON.
        }

        throw new Error(message);
    }

    return response.status === 204 ? null : response.json();
}

function abrirModal(propriedade = null) {
    const modal = $('#modal-propriedade');
    $('#form-propriedade').reset();

    $('#propriedade-id').value = propriedade?.id || '';
    $('#modal-tipo').textContent = propriedade ? 'EDITAR PROPRIEDADE' : 'NOVA PROPRIEDADE';
    $('#modal-titulo').textContent = propriedade ? 'Editar propriedade' : 'Cadastrar propriedade';

    $('#prop-nome').value = propriedade?.nome || '';
    $('#prop-area').value = propriedade?.areaHectares ?? '';
    $('#prop-cep').value = propriedade?.cep || '';
    $('#prop-estado').value = propriedade?.estado || '';
    if ($('#prop-uf')) $('#prop-uf').value = propriedade?.uf || '';
    if ($('#prop-regiao')) $('#prop-regiao').value = propriedade?.regiao || '';
    if ($('#prop-ddd')) $('#prop-ddd').value = propriedade?.ddd || '';
    if ($('#prop-ibge')) $('#prop-ibge').value = propriedade?.codigoIbge || propriedade?.ibge || '';
    if ($('#prop-complemento')) $('#prop-complemento').value = propriedade?.complemento || '';
    $('#prop-cidade').value = propriedade?.cidade || '';
    $('#prop-bairro').value = propriedade?.bairro || '';
    $('#prop-endereco').value = propriedade?.endereco || '';
    $('#prop-descricao').value = propriedade?.descricao || '';
    $('#prop-latitude').value = propriedade?.latitude ?? '';
    $('#prop-longitude').value = propriedade?.longitude ?? '';
    $('#prop-altitude').value = propriedade?.altitude ?? '';

    $('#location-status').className = 'location-status hidden';
    atualizarResumoLocalizacao(propriedade);
    modal.classList.remove('hidden');
    modal.setAttribute('aria-hidden', 'false');
    setTimeout(() => $('#prop-nome').focus(), 80);
}

function fecharModal() {
    $('#modal-propriedade').classList.add('hidden');
    $('#modal-propriedade').setAttribute('aria-hidden', 'true');
}

function atualizarStats(lista) {
    $('#stat-total').textContent = lista.length;

    const area = lista.reduce(
        (sum, propriedade) => sum + (Number(propriedade.areaHectares) || 0),
        0
    );

    $('#stat-area').textContent = `${area.toLocaleString('pt-BR', { maximumFractionDigits: 2 })} ha`;
    $('#stat-cidades').textContent = new Set(
        lista.map(propriedade => (propriedade.cidade || propriedade.estado || '').trim())
            .filter(Boolean)
    ).size;

    $('#contador-propriedades').textContent = `${lista.length} ${
        lista.length === 1 ? 'propriedade' : 'propriedades'
    }`;
}

function card(propriedade) {
    const selecionada = String(localStorage.getItem('greenday_propriedade_id')) === String(propriedade.id);
    const estadoUf = propriedade.estado
        ? `${propriedade.estado}${propriedade.uf ? ` (${propriedade.uf})` : ''}`
        : (propriedade.uf || 'Estado não informado');
    const local = [propriedade.cidade, estadoUf]
        .filter(Boolean)
        .join(' · ') || propriedade.endereco || 'Localização não informada';
    const cep = propriedade.cep ? `CEP ${formatarCep(propriedade.cep)}` : 'CEP não informado';
    const regiao = propriedade.regiao ? ` · ${propriedade.regiao}` : '';

    return `<article class="property-card ${selecionada ? 'selected' : ''}">
        <div class="property-card-top">
            <div class="property-icon">🏡</div>
            <span class="property-status">${selecionada ? '● EM USO' : 'PROPRIEDADE'}</span>
        </div>
        <h2>${escapeHtml(propriedade.nome)}</h2>
        <p class="property-location">📍 ${escapeHtml(local)}</p>
        <p class="property-location property-location-secondary">${escapeHtml(cep)}${escapeHtml(regiao)}</p>
        <div class="property-metrics">
            <div><b>${propriedade.areaHectares ?? '—'}</b><span>hectares</span></div>
            <div><b>${propriedade.cidade ? escapeHtml(propriedade.cidade) : '—'}</b><span>cidade</span></div>
        </div>
        ${propriedade.descricao
            ? `<p class="property-description">${escapeHtml(propriedade.descricao)}</p>`
            : ''}
        <div class="property-actions">
            <button class="btn-open" data-open="${propriedade.id}">Abrir dashboard →</button>
            <button class="icon-btn" title="Editar" data-edit="${propriedade.id}">✎</button>
            <button class="icon-btn danger" title="Excluir" data-delete="${propriedade.id}">⌫</button>
        </div>
    </article>`;
}

function render(lista = propriedadesCache) {
    const grid = $('#lista-propriedades');
    const vazio = $('#vazio-propriedades');

    grid.innerHTML = lista.map(card).join('');
    vazio.classList.toggle('hidden', propriedadesCache.length !== 0);

    if (propriedadesCache.length !== 0 && lista.length === 0) {
        grid.innerHTML = '<div class="empty-search">Nenhuma propriedade encontrada para esta busca.</div>';
    }

    atualizarStats(propriedadesCache);
}

async function carregarPropriedades() {
    $('#loading-propriedades').classList.remove('hidden');

    try {
        propriedadesCache = await request(API_PROPRIEDADES, {
            headers: cabecalhosAutenticados()
        });

        const selecionadaId = localStorage.getItem('greenday_propriedade_id');

        if (
            selecionadaId &&
            !propriedadesCache.some(propriedade => String(propriedade.id) === String(selecionadaId))
        ) {
            localStorage.removeItem('greenday_propriedade_id');
        }

        render();
    } catch (error) {
        $('#lista-propriedades').innerHTML = `
            <div class="empty-search">
                ⚠️ ${escapeHtml(error.message)}<br>
                <small>Faça login novamente e tente de novo.</small>
            </div>`;
    } finally {
        $('#loading-propriedades').classList.add('hidden');
    }
}

function atualizarResumoLocalizacao(localizacao = null) {
    const box = $('#location-summary');
    if (!box) return;

    if (!localizacao || !(localizacao.cep || localizacao.cidade || localizacao.estado || localizacao.uf)) {
        box.classList.add('hidden');
        box.innerHTML = '';
        return;
    }

    const estadoUf = localizacao.estado
        ? `${localizacao.estado}${localizacao.uf ? ` (${localizacao.uf})` : ''}`
        : (localizacao.uf || 'Não identificado');

    const enderecoCompleto = [
        localizacao.endereco,
        localizacao.complemento,
        localizacao.bairro,
        localizacao.cidade
    ].filter(Boolean).join(' · ');

    box.classList.remove('hidden');
    box.innerHTML = `
        <div class="location-summary-head">
            <strong>✓ Localização identificada</strong>
            <span>${escapeHtml(localizacao.cep ? `CEP ${formatarCep(localizacao.cep)}` : 'CEP não informado')}</span>
        </div>
        <div class="location-summary-grid">
            <div><span>Estado / UF</span><b>${escapeHtml(estadoUf)}</b></div>
            <div><span>Região</span><b>${escapeHtml(localizacao.regiao || 'Não informada')}</b></div>
            <div><span>Cidade</span><b>${escapeHtml(localizacao.cidade || 'Não informada')}</b></div>
            <div><span>Bairro</span><b>${escapeHtml(localizacao.bairro || 'Não informado')}</b></div>
            <div class="location-summary-wide"><span>Endereço</span><b>${escapeHtml(enderecoCompleto || 'Não informado')}</b></div>
            <div><span>DDD</span><b>${escapeHtml(localizacao.ddd || 'Não informado')}</b></div>
            <div><span>IBGE</span><b>${escapeHtml(localizacao.ibge || 'Não informado')}</b></div>
        </div>
    `;
}

function setLocationStatus(message, type = 'info') {
    const box = $('#location-status');
    if (!box) return;

    box.textContent = message;
    box.className = `location-status ${type}`;
}

function normalizarCep(valor) {
    return String(valor || '').replace(/\D/g, '').slice(0, 8);
}

function formatarCep(valor) {
    const cep = normalizarCep(valor);
    return cep.length > 5 ? `${cep.slice(0, 5)}-${cep.slice(5)}` : cep;
}

async function preencherEnderecoPorCep() {
    const input = $('#prop-cep');
    if (!input) return;

    const cep = normalizarCep(input.value);
    input.value = formatarCep(cep);

    if (cep.length !== 8) {
        if (cep.length > 0) {
            setLocationStatus('⚠️ Informe um CEP válido com 8 dígitos.', 'warning');
        }
        return;
    }

    try {
        setLocationStatus('🔎 Consultando CEP e localização...', 'loading');

        // O frontend consulta o backend em vez de chamar serviços externos diretamente.
        // Isso centraliza a integração, permite reaproveitamento pela API e faz com
        // que o servidor possa guardar também as coordenadas usadas pelo clima.
        const response = await request(`/api/localizacao/cep/${cep}`, {
            headers: cabecalhosAutenticados()
        });

        $('#prop-endereco').value = response.logradouro || '';
        if ($('#prop-complemento')) $('#prop-complemento').value = response.complemento || '';
        $('#prop-bairro').value = response.bairro || '';
        $('#prop-cidade').value = response.cidade || '';
        $('#prop-estado').value = response.estado || response.uf || '';
        if ($('#prop-uf')) $('#prop-uf').value = response.uf || '';
        if ($('#prop-regiao')) $('#prop-regiao').value = response.regiao || '';
        if ($('#prop-ddd')) $('#prop-ddd').value = response.ddd || '';
        if ($('#prop-ibge')) $('#prop-ibge').value = response.ibge || '';
        if ($('#prop-latitude')) $('#prop-latitude').value = response.latitude ?? '';
        if ($('#prop-longitude')) $('#prop-longitude').value = response.longitude ?? '';
        if ($('#prop-altitude') && response.altitude != null) $('#prop-altitude').value = response.altitude;

        atualizarResumoLocalizacao({
            cep: response.cep || cep,
            logradouro: response.logradouro,
            endereco: response.logradouro,
            complemento: response.complemento,
            bairro: response.bairro,
            cidade: response.cidade,
            estado: response.estado,
            uf: response.uf,
            regiao: response.regiao,
            ibge: response.ibge,
            ddd: response.ddd
        });

        $('#coordinates-box').open = true;
        setLocationStatus(
            `✓ ${response.cidade || 'Localidade localizada'}${response.uf ? ` · ${response.uf}` : ''}${response.latitude != null ? ' · coordenadas preenchidas' : ''}`,
            'success'
        );
    } catch (error) {
        console.error(error);
        setLocationStatus(
            error.message || '⚠️ Não foi possível consultar o CEP agora. Preencha o endereço manualmente.',
            'warning'
        );
    }
}

async function preencherEnderecoPorCoordenadas(latitude, longitude) {
    try {
        setLocationStatus(
            '🌍 Localização encontrada. Identificando cidade, CEP e endereço...',
            'loading'
        );

        const url = `https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${encodeURIComponent(latitude)}&lon=${encodeURIComponent(longitude)}&zoom=18&addressdetails=1`;
        const response = await fetch(url, {
            headers: { 'Accept': 'application/json' }
        });

        if (!response.ok) {
            throw new Error('Não foi possível identificar o endereço.');
        }

        const data = await response.json();
        const address = data.address || {};
        const cidade = address.city || address.town || address.village || address.municipality || address.county || '';
        const estado = address.state || '';
        const uf = (address['ISO3166-2-lvl4'] || '').replace(/^BR-/, '');
        const endereco = [address.road, address.house_number].filter(Boolean).join(', ') || data.display_name || '';
        const bairro = address.neighbourhood || address.suburb || address.district || '';
        const cep = normalizarCep(address.postcode);

        if (cep.length === 8) {
            // Quando o reverse geocoding devolve um CEP, fazemos uma segunda consulta
            // ao endpoint do GreenDay. Isso recupera os campos postais que o Nominatim
            // normalmente não fornece, como DDD, IBGE e a região brasileira.
            $('#prop-cep').value = formatarCep(cep);
            try {
                const dadosCep = await request(`/api/localizacao/cep/${cep}`, {
                    headers: cabecalhosAutenticados()
                });

                $('#prop-endereco').value = dadosCep.logradouro || endereco;
                if ($('#prop-complemento')) $('#prop-complemento').value = dadosCep.complemento || '';
                $('#prop-bairro').value = dadosCep.bairro || bairro;
                $('#prop-cidade').value = dadosCep.cidade || cidade;
                $('#prop-estado').value = dadosCep.estado || estado || dadosCep.uf || '';
                if ($('#prop-uf')) $('#prop-uf').value = dadosCep.uf || uf || '';
                if ($('#prop-regiao')) $('#prop-regiao').value = dadosCep.regiao || '';
                if ($('#prop-ddd')) $('#prop-ddd').value = dadosCep.ddd || '';
                if ($('#prop-ibge')) $('#prop-ibge').value = dadosCep.ibge || '';

                atualizarResumoLocalizacao({
                    cep: dadosCep.cep || cep,
                    endereco: dadosCep.logradouro || endereco,
                    complemento: dadosCep.complemento,
                    bairro: dadosCep.bairro || bairro,
                    cidade: dadosCep.cidade || cidade,
                    estado: dadosCep.estado || estado,
                    uf: dadosCep.uf || uf,
                    regiao: dadosCep.regiao,
                    ibge: dadosCep.ibge,
                    ddd: dadosCep.ddd
                });
            } catch (cepError) {
                console.warn('Não foi possível enriquecer a localização pelo CEP:', cepError);
                $('#prop-cidade').value = cidade;
                $('#prop-estado').value = estado;
                if ($('#prop-uf')) $('#prop-uf').value = uf;
                if ($('#prop-bairro')) $('#prop-bairro').value = bairro;
                if ($('#prop-endereco')) $('#prop-endereco').value = endereco;
            }
        } else {
            $('#prop-cidade').value = cidade;
            $('#prop-estado').value = estado;
            if ($('#prop-uf')) $('#prop-uf').value = uf;
            if ($('#prop-bairro')) $('#prop-bairro').value = bairro;
            if ($('#prop-endereco')) $('#prop-endereco').value = endereco;

            atualizarResumoLocalizacao({
                cep: '',
                endereco,
                bairro,
                cidade,
                estado,
                uf
            });
        }

        $('#prop-latitude').value = Number(latitude).toFixed(6);
        $('#prop-longitude').value = Number(longitude).toFixed(6);

        atualizarResumoLocalizacao({
            cep: $('#prop-cep').value,
            endereco: $('#prop-endereco').value,
            complemento: $('#prop-complemento')?.value,
            bairro: $('#prop-bairro').value,
            cidade: $('#prop-cidade').value,
            estado: $('#prop-estado').value,
            uf: $('#prop-uf')?.value,
            regiao: $('#prop-regiao')?.value,
            ibge: $('#prop-ibge')?.value,
            ddd: $('#prop-ddd')?.value
        });

        setLocationStatus(
            `✓ Localização atual aplicada. ${$('#prop-cidade').value || 'Localidade identificada'}${$('#prop-uf')?.value ? ` · ${$('#prop-uf').value}` : ''}`,
            'success'
        );
    } catch (error) {
        console.error(error);
        setLocationStatus(
            '✓ Coordenadas preenchidas, mas não foi possível completar o endereço automaticamente.',
            'warning'
        );
    }
}

function usarMinhaLocalizacao() {
    if (!navigator.geolocation) {
        setLocationStatus('⚠️ Seu navegador não suporta geolocalização.', 'error');
        return;
    }

    const button = $('#btn-usar-localizacao');
    const original = button.textContent;
    button.disabled = true;
    button.textContent = 'Localizando...';

    setLocationStatus('📍 Solicitando permissão e obtendo sua localização...', 'loading');

    navigator.geolocation.getCurrentPosition(
        async (position) => {
            const { latitude, longitude, altitude, accuracy } = position.coords;

            $('#prop-latitude').value = Number(latitude).toFixed(6);
            $('#prop-longitude').value = Number(longitude).toFixed(6);

            if (altitude !== null && Number.isFinite(altitude)) {
                $('#prop-altitude').value = Number(altitude).toFixed(1);
            }

            $('#coordinates-box').open = true;
            setLocationStatus(
                `✓ Coordenadas capturadas com precisão aproximada de ${Math.round(accuracy)} metros.`,
                'success'
            );

            button.disabled = false;
            button.textContent = original;
            await preencherEnderecoPorCoordenadas(latitude, longitude);
        },
        (error) => {
            const messages = {
                1: '⚠️ Permissão de localização negada. Você pode preencher os campos manualmente.',
                2: '⚠️ Não foi possível determinar sua localização.',
                3: '⚠️ A localização demorou demais. Tente novamente.'
            };

            setLocationStatus(messages[error.code] || '⚠️ Não foi possível obter sua localização.', 'error');
            button.disabled = false;
            button.textContent = original;
        },
        {
            enableHighAccuracy: true,
            timeout: 15000,
            maximumAge: 30000
        }
    );
}

$('#prop-cep')?.addEventListener('input', (event) => {
    event.target.value = formatarCep(event.target.value);
});

$('#prop-cep')?.addEventListener('blur', preencherEnderecoPorCep);
$('#btn-usar-localizacao')?.addEventListener('click', usarMinhaLocalizacao);
$('#btn-nova-propriedade')?.addEventListener('click', () => abrirModal());
$('#btn-primeira-propriedade')?.addEventListener('click', () => abrirModal());
document.querySelectorAll('[data-close]').forEach(button => button.addEventListener('click', fecharModal));

$('#modal-propriedade')?.addEventListener('click', (event) => {
    if (event.target.id === 'modal-propriedade') fecharModal();
});

$('#form-propriedade')?.addEventListener('submit', async (event) => {
    event.preventDefault();

    const id = $('#propriedade-id').value;
    const numeroOuNulo = (selector) => {
        const value = $(selector).value.trim().replace(',', '.');
        return value === '' ? null : Number(value);
    };

    const dados = {
        nome: $('#prop-nome').value.trim(),
        areaHectares: numeroOuNulo('#prop-area'),
        cep: normalizarCep($('#prop-cep').value) || null,
        estado: $('#prop-estado').value.trim() || null,
        complemento: $('#prop-complemento')?.value.trim() || null,
        regiao: $('#prop-regiao')?.value.trim() || null,
        uf: $('#prop-uf')?.value.trim().toUpperCase() || null,
        codigoIbge: $('#prop-ibge')?.value.trim() || null,
        ddd: $('#prop-ddd')?.value.trim() || null,
        cidade: $('#prop-cidade').value.trim() || null,
        bairro: $('#prop-bairro').value.trim() || null,
        endereco: $('#prop-endereco').value.trim() || null,
        descricao: $('#prop-descricao').value.trim() || null,
        latitude: numeroOuNulo('#prop-latitude'),
        longitude: numeroOuNulo('#prop-longitude'),
        altitude: numeroOuNulo('#prop-altitude')
    };

    const button = $('#btn-salvar-propriedade');
    button.disabled = true;
    button.textContent = 'Salvando...';

    try {
        await request(
            id ? `${API_PROPRIEDADES}/${id}` : API_PROPRIEDADES,
            {
                method: id ? 'PUT' : 'POST',
                headers: headersJson(),
                body: JSON.stringify(dados)
            }
        );

        fecharModal();
        showToast(
            id
                ? 'Propriedade atualizada com sucesso!'
                : 'Propriedade cadastrada! Agora escolha a fazenda para começar a gestão.'
        );
        await carregarPropriedades();
    } catch (error) {
        showToast(error.message, 'error');
    } finally {
        button.disabled = false;
        button.textContent = 'Salvar propriedade 🌿';
    }
});

$('#busca-propriedade')?.addEventListener('input', (event) => {
    const query = event.target.value.toLowerCase().trim();

    render(
        propriedadesCache.filter(propriedade =>
            [propriedade.nome, propriedade.cidade, propriedade.estado, propriedade.endereco]
                .some(value => (value || '').toLowerCase().includes(query))
        )
    );
});

$('#lista-propriedades')?.addEventListener('click', async (event) => {
    const button = event.target.closest('button');
    if (!button) return;

    const id = button.dataset.open || button.dataset.edit || button.dataset.delete;
    const propriedade = propriedadesCache.find(item => String(item.id) === String(id));
    if (!propriedade) return;

    if (button.dataset.open) {
        localStorage.setItem('greenday_propriedade_id', propriedade.id);
        window.location.href = `/dashboard?propriedadeId=${encodeURIComponent(propriedade.id)}`;
        return;
    }

    if (button.dataset.edit) {
        abrirModal(propriedade);
        return;
    }

    if (button.dataset.delete && confirm(`Excluir a propriedade "${propriedade.nome}"?`)) {
        try {
            await request(`${API_PROPRIEDADES}/${propriedade.id}`, {
                method: 'DELETE',
                headers: cabecalhosAutenticados()
            });

            if (String(localStorage.getItem('greenday_propriedade_id')) === String(propriedade.id)) {
                localStorage.removeItem('greenday_propriedade_id');
            }

            await carregarPropriedades();
            showToast('Propriedade excluída.', 'success');
        } catch (error) {
            showToast(error.message, 'error');
        }
    }
});

carregarPropriedades();
