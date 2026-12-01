package br.com.senai.greenday.service;

import br.com.senai.greenday.dto.CulturaEntradaDTO;
import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.CatalogoCultura;
import br.com.senai.greenday.model.Cultura;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.repository.CulturaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CulturaService {

    private final CulturaRepository culturaRepository;
    private final PropriedadeService propriedadeService;
    private final CatalogoCulturaService catalogoCulturaService;

    public Cultura criar(Long propriedadeId, CulturaEntradaDTO dados) {
        Propriedade propriedade = propriedadeService.buscarPorId(propriedadeId);
        CatalogoCultura catalogo = buscarCatalogoObrigatorio(dados.getCatalogoCulturaId());

        validarArea(dados.getAreaOcupadaHectares(), propriedade, null);

        Cultura cultura = new Cultura();
        cultura.setNome(catalogo.getNome());
        cultura.setCatalogoCultura(catalogo);
        cultura.setVariedade(normalizarTexto(dados.getVariedade()));
        cultura.setDataPlantio(dados.getDataPlantio());
        cultura.setPrevisaoColheita(calcularPrevisaoColheita(dados.getDataPlantio(), catalogo));
        cultura.setAreaOcupadaHectares(dados.getAreaOcupadaHectares());
        cultura.setPropriedade(propriedade);

        return culturaRepository.save(cultura);
    }

    public List<Cultura> listarPorPropriedade(Long propriedadeId) {
        return culturaRepository.findByPropriedadeId(propriedadeId);
    }

    public Cultura buscarPorId(Long id) {
        return culturaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cultura nao encontrada: " + id));
    }

    public Cultura atualizar(Long propriedadeId, Long id, CulturaEntradaDTO dados) {
        Cultura cultura = buscarDaPropriedade(id, propriedadeId);
        Propriedade propriedade = propriedadeService.buscarPorId(propriedadeId);
        CatalogoCultura catalogo = buscarCatalogoObrigatorio(dados.getCatalogoCulturaId());

        validarArea(dados.getAreaOcupadaHectares(), propriedade, id);

        cultura.setNome(catalogo.getNome());
        cultura.setCatalogoCultura(catalogo);
        cultura.setVariedade(normalizarTexto(dados.getVariedade()));
        cultura.setDataPlantio(dados.getDataPlantio());
        cultura.setPrevisaoColheita(calcularPrevisaoColheita(dados.getDataPlantio(), catalogo));
        cultura.setAreaOcupadaHectares(dados.getAreaOcupadaHectares());

        return culturaRepository.save(cultura);
    }

    /** Exclui somente uma cultura pertencente à propriedade selecionada. */
    public void excluir(Long propriedadeId, Long id) {
        culturaRepository.delete(buscarDaPropriedade(id, propriedadeId));
    }

    public Cultura buscarDaPropriedade(Long id, Long propriedadeId) {
        return culturaRepository.findByIdAndPropriedadeId(id, propriedadeId)
                .orElseThrow(() -> new ResourceNotFoundException("Cultura nao encontrada na propriedade informada."));
    }

    /**
     * A área de uma lavoura não pode ultrapassar a área cadastrada da fazenda.
     * Isso é uma regra de negócio simples, mas muito útil para impedir dados
     * fisicamente incoerentes no banco.
     */
    private void validarArea(Double areaCultura, Propriedade propriedade, Long culturaIdEmEdicao) {
        if (areaCultura != null && areaCultura < 0) {
            throw new IllegalArgumentException("A área da cultura não pode ser negativa.");
        }

        if (areaCultura == null || propriedade.getAreaHectares() == null) {
            return;
        }

        if (areaCultura > propriedade.getAreaHectares()) {
            throw new IllegalArgumentException("A área da cultura não pode ser maior que a área da propriedade.");
        }

        double areaJaOcupada = culturaRepository.somarAreaOcupada(propriedade.getId(), culturaIdEmEdicao);
        double areaTotal = areaJaOcupada + areaCultura;

        if (areaTotal > propriedade.getAreaHectares()) {
            throw new IllegalArgumentException(
                    String.format(
                            "A área total das culturas (%.2f ha) ultrapassaria a área da propriedade (%.2f ha).",
                            areaTotal,
                            propriedade.getAreaHectares()
                    )
            );
        }
    }

    private CatalogoCultura buscarCatalogoObrigatorio(Long catalogoCulturaId) {
        if (catalogoCulturaId == null) {
            throw new IllegalArgumentException("Selecione um cultivo do catálogo.");
        }

        return catalogoCulturaService.buscar(catalogoCulturaId);
    }

    /**
     * A previsão de colheita passa a ser uma estimativa calculada pelo sistema.
     * O ciclo médio do catálogo não substitui o planejamento agronômico real;
     * ele apenas evita pedir ao usuário uma data que pode ser estimada a partir
     * do plantio e de um ciclo de referência.
     */
    private LocalDate calcularPrevisaoColheita(LocalDate dataPlantio, CatalogoCultura catalogo) {
        if (dataPlantio == null || catalogo.getCicloMedioDias() == null) {
            return null;
        }

        return dataPlantio.plusDays(catalogo.getCicloMedioDias());
    }

    private String normalizarTexto(String texto) {
        if (texto == null) return null;
        String normalizado = texto.trim();
        return normalizado.isEmpty() ? null : normalizado;
    }
}
