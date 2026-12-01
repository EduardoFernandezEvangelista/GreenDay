(() => {
    const chat = document.getElementById('ia-chat');
    const form = document.getElementById('ia-form');
    const entrada = document.getElementById('ia-pergunta');
    const botao = document.getElementById('ia-enviar');
    const sugestoes = document.getElementById('ia-sugestoes');
    const limpar = document.getElementById('ia-limpar');

    if (!chat || !form || !entrada || !botao) return;

    const MAX_HISTORICO = 12;
    const propriedadeId = typeof obterPropriedadeId === 'function' ? obterPropriedadeId() : null;
    let historico = [];
    let ocupado = false;

    function escaparHtml(texto) {
        const div = document.createElement('div');
        div.textContent = texto;
        return div.innerHTML;
    }

    function formatarResposta(texto) {
        const inline = (t) => t
            .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
            .replace(/`([^`]+)`/g, '<code>$1</code>');

        let html = '';
        let listaAberta = null;
        const fecharLista = () => {
            if (listaAberta) {
                html += `</${listaAberta}>`;
                listaAberta = null;
            }
        };

        for (const linhaBruta of escaparHtml(texto).split(/\r?\n/)) {
            const linha = linhaBruta.trim();
            if (!linha) {
                fecharLista();
                continue;
            }

            const cabecalho = linha.match(/^#{1,4}\s+(.*)$/);
            if (cabecalho) {
                fecharLista();
                html += `<h4>${inline(cabecalho[1])}</h4>`;
                continue;
            }

            const item = linha.match(/^(?:[-*•]|\d+[.)])\s+(.*)$/);
            if (item) {
                const tipo = /^\d/.test(linha) ? 'ol' : 'ul';
                if (listaAberta !== tipo) {
                    fecharLista();
                    html += `<${tipo}>`;
                    listaAberta = tipo;
                }
                html += `<li>${inline(item[1])}</li>`;
                continue;
            }

            fecharLista();
            html += `<p>${inline(linha)}</p>`;
        }
        fecharLista();
        return html;
    }

    function adicionarMensagem(papel, conteudo, formatado) {
        const wrapper = document.createElement('div');
        wrapper.className = papel === 'user' ? 'ia-mensagem ia-mensagem-usuario' : 'ia-mensagem ia-mensagem-modelo';

        const avatar = document.createElement('div');
        avatar.className = 'ia-avatar';
        avatar.textContent = papel === 'user' ? '🧑‍🌾' : '🌿';

        const balao = document.createElement('div');
        balao.className = 'ia-balao';
        if (formatado) {
            balao.innerHTML = formatarResposta(conteudo);
        } else {
            balao.textContent = conteudo;
        }

        wrapper.append(avatar, balao);
        chat.appendChild(wrapper);
        chat.scrollTop = chat.scrollHeight;
        return balao;
    }

    function ajustarAltura() {
        entrada.style.height = 'auto';
        entrada.style.height = Math.min(entrada.scrollHeight, 160) + 'px';
    }

    function anexarFeedback(balao, historicoId) {
        if (!historicoId) return;
        const acoes = document.createElement('div');
        acoes.className = 'ia-feedback';
        acoes.innerHTML = '<button type="button" data-avaliacao="POSITIVA" title="Resposta boa">👍</button>'
                + '<button type="button" data-avaliacao="NEGATIVA" title="Resposta ruim">👎</button>';
        acoes.querySelectorAll('button').forEach((botaoAvaliacao) => {
            botaoAvaliacao.addEventListener('click', async () => {
                const avaliacao = botaoAvaliacao.dataset.avaliacao;
                let correcao = null;
                if (avaliacao === 'NEGATIVA') {
                    correcao = window.prompt('O que está errado? Sua correção será lembrada nas próximas respostas.');
                    if (correcao === null) return;
                }
                botaoAvaliacao.disabled = true;
                try {
                    await fetch(`/api/ia/historico/${historicoId}/feedback`, {
                        method: 'POST',
                        headers: cabecalhosAutenticados({ 'Content-Type': 'application/json' }),
                        body: JSON.stringify({ avaliacao, correcao })
                    });
                    acoes.querySelectorAll('button').forEach((b) => { b.disabled = true; });
                    const aviso = document.createElement('span');
                    aviso.className = 'ia-feedback-ok';
                    aviso.textContent = 'Obrigado! Vou aprender com isso.';
                    acoes.appendChild(aviso);
                } catch (erro) {
                    botaoAvaliacao.disabled = false;
                }
            });
        });
        balao.appendChild(acoes);
    }

    async function carregarHistorico() {
        try {
            const resposta = await fetch('/api/ia/historico', {
                headers: cabecalhosAutenticados(), cache: 'no-store'
            });
            if (!resposta.ok) return;
            const itens = await resposta.json();
            itens.reverse().forEach((item) => {
                adicionarMensagem('user', item.pergunta, false);
                const balao = adicionarMensagem('model', item.resposta, true);
                anexarFeedback(balao, item.id);
                historico.push({ papel: 'user', conteudo: item.pergunta });
                historico.push({ papel: 'model', conteudo: item.resposta });
            });
            if (historico.length > MAX_HISTORICO) historico = historico.slice(-MAX_HISTORICO);
        } catch (erro) {
        }
    }

    async function carregarMemorias() {
        const lista = document.getElementById('ia-memorias-lista');
        if (!lista) return;
        try {
            const resposta = await fetch('/api/ia/memorias', {
                headers: cabecalhosAutenticados(), cache: 'no-store'
            });
            if (!resposta.ok) return;
            const memorias = await resposta.json();
            lista.innerHTML = '';
            if (!memorias.length) {
                lista.innerHTML = '<p class="ia-memoria-vazia">Nenhuma memória ainda. Ensine algo ao assistente acima.</p>';
                return;
            }
            memorias.forEach((memoria) => {
                const item = document.createElement('div');
                item.className = 'ia-memoria-item';
                const texto = document.createElement('span');
                texto.textContent = `[${memoria.tipo}] ${memoria.conteudo}`;
                const excluir = document.createElement('button');
                excluir.type = 'button';
                excluir.textContent = '✕';
                excluir.title = 'Esquecer esta memória';
                excluir.addEventListener('click', async () => {
                    try {
                        await fetch(`/api/ia/memorias/${memoria.id}`, {
                            method: 'DELETE', headers: cabecalhosAutenticados()
                        });
                        carregarMemorias();
                    } catch (erro) {
                    }
                });
                item.append(texto, excluir);
                lista.appendChild(item);
            });
        } catch (erro) {
        }
    }

    async function enviar(pergunta) {
        if (ocupado) return;
        const texto = pergunta.trim();
        if (!texto) return;

        ocupado = true;
        botao.disabled = true;
        entrada.value = '';
        ajustarAltura();
        sugestoes?.classList.add('hidden');

        adicionarMensagem('user', texto, false);
        const balao = adicionarMensagem('model', '', true);
        balao.innerHTML = '<span class="ia-digitando"><span></span><span></span><span></span></span>';

        try {
            const resposta = await fetch('/api/ia/perguntar', {
                method: 'POST',
                headers: cabecalhosAutenticados({ 'Content-Type': 'application/json' }),
                body: JSON.stringify({ pergunta: texto, historico, propriedadeId })
            });

            const dados = await resposta.json().catch(() => null);
            if (!resposta.ok) {
                throw new Error(dados?.mensagem || 'Não foi possível obter a resposta agora.');
            }

                const textoResposta = dados?.resposta || '';
                balao.innerHTML = formatarResposta(textoResposta);
                if (Array.isArray(dados?.alertasGerados) && dados.alertasGerados.length) {
                    const aviso = document.createElement('div');
                    aviso.className = 'ia-alertas';
                    aviso.innerHTML = '<b>Alertas registrados:</b> '
                        + dados.alertasGerados.map(item => escaparHtml(item)).join(' · ');
                    balao.appendChild(aviso);
                }
                anexarFeedback(balao, dados?.historicoId);
                if (dados?.modelo === 'memoria') carregarMemorias();
                historico.push({ papel: 'user', conteudo: texto });
            historico.push({ papel: 'model', conteudo: textoResposta });
            if (historico.length > MAX_HISTORICO) {
                historico = historico.slice(-MAX_HISTORICO);
            }
        } catch (erro) {
            balao.innerHTML = `<p class="ia-erro">⚠ ${escaparHtml(erro.message)}</p>`;
        } finally {
            ocupado = false;
            botao.disabled = false;
            chat.scrollTop = chat.scrollHeight;
            entrada.focus();
        }
    }

    form.addEventListener('submit', (event) => {
        event.preventDefault();
        enviar(entrada.value);
    });

    entrada.addEventListener('input', ajustarAltura);
    entrada.addEventListener('keydown', (event) => {
        if (event.key === 'Enter' && !event.shiftKey) {
            event.preventDefault();
            enviar(entrada.value);
        }
    });

    sugestoes?.querySelectorAll('.ia-sugestao').forEach((chip) => {
        chip.addEventListener('click', () => enviar(chip.textContent));
    });

    limpar?.addEventListener('click', () => {
        if (ocupado) return;
        historico = [];
        chat.querySelectorAll('.ia-mensagem').forEach((mensagem, indice) => {
            if (indice > 0) mensagem.remove();
        });
        sugestoes?.classList.remove('hidden');
        entrada.focus();
    });

    async function carregarContexto() {
        const indicador = document.getElementById('ia-contexto');
        if (!indicador) return;
        if (!propriedadeId) {
            indicador.textContent = 'Usando os dados da sua primeira fazenda cadastrada, se houver.';
            return;
        }
        try {
            const resposta = await fetch(`/api/propriedades/${encodeURIComponent(propriedadeId)}`, {
                headers: typeof cabecalhosAutenticados === 'function' ? cabecalhosAutenticados() : {},
                cache: 'no-store'
            });
            if (!resposta.ok) throw new Error('falha ao carregar');
            const propriedade = await resposta.json();
            indicador.textContent = `Contexto ativo: ${propriedade.nome} — a IA usa seus dados cadastrados.`;
        } catch (erro) {
            indicador.textContent = 'Não foi possível carregar o contexto da fazenda ativa.';
        }
    }

    const formMemoria = document.getElementById('ia-memoria-form');
    formMemoria?.addEventListener('submit', async (event) => {
        event.preventDefault();
        const entradaMemoria = document.getElementById('ia-memoria-input');
        const conteudo = (entradaMemoria.value || '').trim();
        if (!conteudo) return;
        try {
            const resposta = await fetch('/api/ia/memorias', {
                method: 'POST',
                headers: cabecalhosAutenticados({ 'Content-Type': 'application/json' }),
                body: JSON.stringify({ conteudo })
            });
            if (resposta.ok) {
                entradaMemoria.value = '';
                carregarMemorias();
            }
        } catch (erro) {
        }
    });

    carregarContexto();
    carregarHistorico();
    carregarMemorias();
})();