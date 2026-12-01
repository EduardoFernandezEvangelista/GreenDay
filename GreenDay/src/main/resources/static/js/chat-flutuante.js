(() => {
    document.addEventListener('DOMContentLoaded', () => {
        if (document.getElementById('chat-flutuante')) return;

        if (!document.querySelector('link[href*="chat-flutuante.css"]')) {
            const link = document.createElement('link');
            link.rel = 'stylesheet';
            link.href = '/css/chat-flutuante.css?v=2';
            document.head.appendChild(link);
        }

        const raiz = document.createElement('div');
        raiz.className = 'chat-flutuante';
        raiz.id = 'chat-flutuante';
        raiz.innerHTML = `
            <section class="cf-painel" role="dialog" aria-label="Conversa com o assistente agrícola" aria-hidden="true">
                <header class="cf-cabecalho">
                    <span class="cf-avatar">🌿</span>
                    <div class="cf-titulo">
                        <strong>Assistente IA</strong>
                        <small class="cf-contexto">Dúvidas sobre sua lavoura</small>
                    </div>
                    <a class="cf-expandir" href="/assistente" title="Abrir chat completo" aria-label="Abrir chat completo">↗</a>
                    <button type="button" class="cf-fechar" aria-label="Fechar chat">✕</button>
                </header>
                <div class="cf-mensagens" aria-live="polite">
                    <div class="cf-mensagem cf-mensagem-modelo">
                        <div class="cf-balao">Olá! Sou o assistente do GreenDay. Posso ajudar com plantio, irrigação, pragas e clima, usando os dados da sua fazenda. O que você quer saber?</div>
                    </div>
                </div>
                <div class="cf-sugestoes">
                    <button type="button" class="cf-sugestao">Quando plantar milho?</button>
                    <button type="button" class="cf-sugestao">Como irrigar minha lavoura?</button>
                    <button type="button" class="cf-sugestao">Lembre-se: meu solo é argiloso</button>
                </div>
                <form class="cf-form">
                    <input class="cf-entrada" type="text" maxlength="2000" autocomplete="off"
                           placeholder="Escreva sua dúvida..." aria-label="Pergunta para o assistente">
                    <button class="cf-enviar" type="submit" aria-label="Enviar pergunta">➤</button>
                </form>
            </section>
            <button type="button" class="cf-botao" aria-label="Abrir assistente IA"
                    aria-expanded="false" aria-controls="cf-painel">💬</button>
        `;
        document.body.appendChild(raiz);

        const botao = raiz.querySelector('.cf-botao');
        const painel = raiz.querySelector('.cf-painel');
        const mensagens = raiz.querySelector('.cf-mensagens');
        const entrada = raiz.querySelector('.cf-entrada');
        const form = raiz.querySelector('.cf-form');
        const fechar = raiz.querySelector('.cf-fechar');
        const sugestoes = raiz.querySelector('.cf-sugestoes');
        const enviarBotao = raiz.querySelector('.cf-enviar');
        const contexto = raiz.querySelector('.cf-contexto');
        let aberto = false;
        let ocupado = false;
        let historico = [];

        function propriedadeId() {
            const naUrl = new URLSearchParams(window.location.search).get('propriedadeId');
            if (naUrl) return naUrl;
            if (window.location.pathname === '/propriedades') return null;
            return localStorage.getItem('greenday_propriedade_id');
        }

        function alternar(abrir) {
            aberto = abrir === undefined ? !aberto : abrir;
            raiz.classList.toggle('aberto', aberto);
            botao.setAttribute('aria-expanded', String(aberto));
            painel.setAttribute('aria-hidden', String(!aberto));
            if (aberto) {
                entrada.focus();
                mensagens.scrollTop = mensagens.scrollHeight;
            }
        }

        function adicionarMensagem(papel, conteudo) {
            const wrapper = document.createElement('div');
            wrapper.className = 'cf-mensagem cf-mensagem-' + (papel === 'user' ? 'usuario' : 'modelo');
            const balao = document.createElement('div');
            balao.className = 'cf-balao';
            balao.textContent = conteudo;
            wrapper.appendChild(balao);
            mensagens.appendChild(wrapper);
            mensagens.scrollTop = mensagens.scrollHeight;
            return balao;
        }

        function mostrarDigitando() {
            const wrapper = document.createElement('div');
            wrapper.className = 'cf-mensagem cf-mensagem-modelo';
            wrapper.innerHTML = '<div class="cf-balao cf-digitando"><span></span><span></span><span></span></div>';
            mensagens.appendChild(wrapper);
            mensagens.scrollTop = mensagens.scrollHeight;
            return wrapper;
        }

        function anexarFeedback(balao, historicoId) {
            if (!historicoId) return;
            const acoes = document.createElement('div');
            acoes.className = 'cf-feedback';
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
                            headers: { 'Content-Type': 'application/json' },
                            credentials: 'same-origin',
                            body: JSON.stringify({ avaliacao, correcao })
                        });
                        acoes.querySelectorAll('button').forEach((b) => { b.disabled = true; });
                        const aviso = document.createElement('span');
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
                    credentials: 'same-origin', cache: 'no-store'
                });
                if (!resposta.ok) return;
                const itens = await resposta.json();
                itens.reverse().forEach((item) => {
                    adicionarMensagem('user', item.pergunta);
                    const balao = adicionarMensagem('model', item.resposta);
                    anexarFeedback(balao, item.id);
                    historico.push({ papel: 'user', conteudo: item.pergunta });
                    historico.push({ papel: 'model', conteudo: item.resposta });
                });
                if (historico.length > 12) historico = historico.slice(-12);
            } catch (erro) {
            }
        }

        async function enviar(texto) {
            const pergunta = (texto || '').trim();
            if (!pergunta || ocupado) return;
            ocupado = true;
            entrada.value = '';
            entrada.focus();
            enviarBotao.disabled = true;
            sugestoes.classList.add('cf-oculto');
            adicionarMensagem('user', pergunta);
            const indicador = mostrarDigitando();

            try {
                const resposta = await fetch('/api/ia/perguntar', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    credentials: 'same-origin',
                    body: JSON.stringify({
                        pergunta: pergunta,
                        historico: historico.slice(-12),
                        propriedadeId: propriedadeId()
                    })
                });
                const dados = await resposta.json().catch(() => null);
                if (!resposta.ok) {
                    throw new Error(dados?.mensagem || 'Não foi possível obter a resposta agora.');
                }
                const textoResposta = dados?.resposta || '';
                indicador.remove();
                const balaoResposta = adicionarMensagem('model', textoResposta);
                anexarFeedback(balaoResposta, dados?.historicoId);
                historico.push({ papel: 'user', conteudo: pergunta });
                historico.push({ papel: 'model', conteudo: textoResposta });
                if (historico.length > 12) historico = historico.slice(-12);
            } catch (erro) {
                indicador.remove();
                adicionarMensagem('model', '⚠ ' + erro.message);
            } finally {
                ocupado = false;
                enviarBotao.disabled = false;
            }
        }

        async function carregarContexto() {
            const id = propriedadeId();
            if (!id) return;
            try {
                const resposta = await fetch('/api/propriedades/' + encodeURIComponent(id), {
                    credentials: 'same-origin',
                    cache: 'no-store'
                });
                if (resposta.ok) {
                    const propriedade = await resposta.json();
                    contexto.textContent = 'Dados de ' + propriedade.nome;
                }
            } catch (erro) {
                contexto.textContent = 'Dúvidas sobre sua lavoura';
            }
        }

        botao.addEventListener('click', () => alternar());
        fechar.addEventListener('click', () => alternar(false));
        form.addEventListener('submit', (event) => {
            event.preventDefault();
            enviar(entrada.value);
        });
        sugestoes.querySelectorAll('.cf-sugestao').forEach((chip) => {
            chip.addEventListener('click', () => enviar(chip.textContent));
        });
        document.addEventListener('keydown', (event) => {
            if (event.key === 'Escape' && aberto) alternar(false);
        });
        document.addEventListener('click', (event) => {
            if (aberto && !raiz.contains(event.target)) alternar(false);
        });

        carregarContexto();
        carregarHistorico();
    });
})();
