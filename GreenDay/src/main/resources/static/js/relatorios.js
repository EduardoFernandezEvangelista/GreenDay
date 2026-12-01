/*
 * Monta os resumos e recomendações exibidos na área de relatórios da fazenda ativa.
 */

const propriedadeId = obterPropriedadeId();
const headers = cabecalhosAutenticados({ 'Content-Type': 'application/json' });

async function carregarRelatorios() {
    const resumo = await fetch(`/api/propriedades/${propriedadeId}/relatorios/resumo`, { headers }).then(r => r.json());
    document.getElementById('resumo-propriedade').innerHTML = `
        <p><strong>${resumo.propriedade}</strong></p>
        <p>Culturas: ${resumo.totalCulturas} | Sensores: ${resumo.totalSensores}</p>
        <p>Alertas nao lidos: ${resumo.alertasNaoLidos} | Irrigacoes: ${resumo.totalIrrigacoes}</p>
    `;

    const recomendacoes = await fetch(`/api/propriedades/${propriedadeId}/relatorios/recomendacoes`, { headers }).then(r => r.json());
    document.getElementById('lista-recomendacoes').innerHTML =
        recomendacoes.map(r => `<li>[${r.categoria}] ${r.texto}</li>`).join('') || '<li>Nenhuma recomendacao no momento.</li>';
}

async function gerarRelatorio() {
    const botao = document.getElementById('btn-gerar-relatorio');
    const status = document.getElementById('status-relatorio');
    const periodo = document.getElementById('periodo-relatorio')?.value || 'SEMANAL';
    if (!botao || !propriedadeId) return;

    botao.disabled = true;
    if (status) status.textContent = 'Gerando arquivo...';

    try {
        const resposta = await fetch(
            `/api/propriedades/${propriedadeId}/relatorios/excel?periodo=${encodeURIComponent(periodo)}`,
            { headers }
        );
        if (!resposta.ok) throw new Error('Não foi possível gerar o relatório.');

        const blob = await resposta.blob();
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = `relatorio-greenday-${periodo.toLowerCase()}.xlsx`;
        document.body.appendChild(link);
        link.click();
        link.remove();
        URL.revokeObjectURL(url);
        if (status) status.textContent = 'Relatório gerado com sucesso.';
    } catch (erro) {
        if (status) status.textContent = erro.message;
    } finally {
        botao.disabled = false;
    }
}

document.getElementById('btn-gerar-relatorio')?.addEventListener('click', gerarRelatorio);

if (propriedadeId) carregarRelatorios(); else avisarSemPropriedade('resumo-propriedade');
