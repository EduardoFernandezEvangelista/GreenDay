package br.com.senai.greenday.service;

import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.CatalogoCultura;
import br.com.senai.greenday.repository.CatalogoCulturaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CatalogoCulturaService {

    private final CatalogoCulturaRepository repository;

    /**
     * Lista o catálogo completo. Usado apenas quando precisamos de todas as
     * culturas, independentemente da região da propriedade.
     */
    public List<CatalogoCultura> listar() {
        return repository.findAllByOrderByNomeAsc();
    }

    /**
     * Lista apenas as culturas marcadas como opções para a UF informada.
     *
     * A UF vem da propriedade, e não de uma escolha manual do usuário, para que
     * o catálogo contextual seja coerente com a localização cadastrada.
     */
    public List<CatalogoCultura> listarPorUf(String uf) {
        if (uf == null || uf.isBlank()) {
            return listar();
        }
        return repository.findRecomendadasPorUf(uf.trim().toUpperCase());
    }

    public CatalogoCultura buscar(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cultivo do catálogo não encontrado: " + id));
    }

    public Optional<CatalogoCultura> buscarPorCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return Optional.empty();
        }
        return repository.findByCodigo(codigo.trim().toUpperCase());
    }

    public void aplicarDetalhes(String codigo, CatalogoCultura detalhes) {
        repository.findByCodigo(codigo).ifPresent(cultura -> {
            if (detalhes.getSoloIdeal() != null) cultura.setSoloIdeal(detalhes.getSoloIdeal());
            if (detalhes.getPreparoSolo() != null) cultura.setPreparoSolo(detalhes.getPreparoSolo());
            if (detalhes.getAdubacao() != null) cultura.setAdubacao(detalhes.getAdubacao());
            if (detalhes.getEspacamento() != null) cultura.setEspacamento(detalhes.getEspacamento());
            if (detalhes.getProfundidadePlantio() != null) cultura.setProfundidadePlantio(detalhes.getProfundidadePlantio());
            if (detalhes.getManejoIrrigacao() != null) cultura.setManejoIrrigacao(detalhes.getManejoIrrigacao());
            if (detalhes.getColheita() != null) cultura.setColheita(detalhes.getColheita());
            if (detalhes.getPosColheita() != null) cultura.setPosColheita(detalhes.getPosColheita());
            if (detalhes.getPrincipaisPragas() != null) cultura.setPrincipaisPragas(detalhes.getPrincipaisPragas());
            repository.save(cultura);
        });
    }

    public void criarSeNaoExistir(CatalogoCultura cultura) {
        repository.findByCodigo(cultura.getCodigo())
                .ifPresentOrElse(existing -> {
                    // Mescla os novos estados ao cadastro existente para que o seed
                    // seja idempotente mesmo quando mais de uma inicialização ocorrer.
                    existing.getEstadosRecomendados().addAll(cultura.getEstadosRecomendados());
                    copiarDadosTecnicosQuandoAusentes(existing, cultura);
                    repository.save(existing);
                }, () -> repository.save(cultura));
    }

    private void copiarDadosTecnicosQuandoAusentes(CatalogoCultura destino, CatalogoCultura origem) {
        if (destino.getCategoria() == null) destino.setCategoria(origem.getCategoria());
        if (destino.getNomeCientifico() == null) destino.setNomeCientifico(origem.getNomeCientifico());
        if (destino.getDescricao() == null) destino.setDescricao(origem.getDescricao());
        if (destino.getClimaPreferencial() == null) destino.setClimaPreferencial(origem.getClimaPreferencial());
        if (destino.getTemperaturaMinC() == null) destino.setTemperaturaMinC(origem.getTemperaturaMinC());
        if (destino.getTemperaturaIdealMinC() == null) destino.setTemperaturaIdealMinC(origem.getTemperaturaIdealMinC());
        if (destino.getTemperaturaIdealMaxC() == null) destino.setTemperaturaIdealMaxC(origem.getTemperaturaIdealMaxC());
        if (destino.getTemperaturaMaxC() == null) destino.setTemperaturaMaxC(origem.getTemperaturaMaxC());
        if (destino.getAguaCicloMinMm() == null) destino.setAguaCicloMinMm(origem.getAguaCicloMinMm());
        if (destino.getAguaCicloMaxMm() == null) destino.setAguaCicloMaxMm(origem.getAguaCicloMaxMm());
        if (destino.getUnidadeAguaReferencia() == null) destino.setUnidadeAguaReferencia(origem.getUnidadeAguaReferencia());
        if (destino.getPhMin() == null) destino.setPhMin(origem.getPhMin());
        if (destino.getPhMax() == null) destino.setPhMax(origem.getPhMax());
        if (destino.getFatorDeplecaoMinP() == null) destino.setFatorDeplecaoMinP(origem.getFatorDeplecaoMinP());
        if (destino.getFatorDeplecaoMaxP() == null) destino.setFatorDeplecaoMaxP(origem.getFatorDeplecaoMaxP());
        if (destino.getSensibilidadeAgua() == null) destino.setSensibilidadeAgua(origem.getSensibilidadeAgua());
        if (destino.getOrientacaoUmidadeSolo() == null) destino.setOrientacaoUmidadeSolo(origem.getOrientacaoUmidadeSolo());
        if (destino.getCicloMedioDias() == null) destino.setCicloMedioDias(origem.getCicloMedioDias());
        if (destino.getCicloReferencia() == null) destino.setCicloReferencia(origem.getCicloReferencia());
        if (destino.getFaseCritica() == null) destino.setFaseCritica(origem.getFaseCritica());
        if (destino.getSoloIdeal() == null) destino.setSoloIdeal(origem.getSoloIdeal());
        if (destino.getPreparoSolo() == null) destino.setPreparoSolo(origem.getPreparoSolo());
        if (destino.getAdubacao() == null) destino.setAdubacao(origem.getAdubacao());
        if (destino.getEspacamento() == null) destino.setEspacamento(origem.getEspacamento());
        if (destino.getProfundidadePlantio() == null) destino.setProfundidadePlantio(origem.getProfundidadePlantio());
        if (destino.getManejoIrrigacao() == null) destino.setManejoIrrigacao(origem.getManejoIrrigacao());
        if (destino.getColheita() == null) destino.setColheita(origem.getColheita());
        if (destino.getPosColheita() == null) destino.setPosColheita(origem.getPosColheita());
        if (destino.getPrincipaisPragas() == null) destino.setPrincipaisPragas(origem.getPrincipaisPragas());
        if (destino.getFonte() == null) destino.setFonte(origem.getFonte());
    }
}
