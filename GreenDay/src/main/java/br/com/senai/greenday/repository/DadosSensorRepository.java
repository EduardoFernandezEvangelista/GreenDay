package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.DadosSensor;
import br.com.senai.greenday.model.Sensor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface DadosSensorRepository extends JpaRepository<DadosSensor, Long> {
    List<DadosSensor> findBySensorIdOrderByMedidoEmDesc(Long sensorId);
    Optional<DadosSensor> findFirstBySensorIdOrderByMedidoEmDesc(Long sensorId);
    List<DadosSensor> findBySensorIdAndMedidoEmBetween(Long sensorId, LocalDateTime inicio, LocalDateTime fim);

    /** Recupera somente a última leitura de um tipo de sensor na propriedade. */
    Optional<DadosSensor> findFirstBySensorPropriedadeIdAndSensorTipoOrderByMedidoEmDesc(
            Long propriedadeId, Sensor.Tipo tipo);

    @Modifying
    @Query("delete from DadosSensor d where d.sensor.esp32.id = :esp32Id and d.medidoEm < :limite")
    int excluirHistoricoIoTAntigo(@Param("esp32Id") Long esp32Id, @Param("limite") LocalDateTime limite);

    @Modifying
    @Query("delete from DadosSensor d where d.sensor.id = :sensorId")
    void excluirPorSensor(@Param("sensorId") Long sensorId);

    /** Média diária de um tipo de sensor, usada no gráfico de sete dias do dashboard. */
    @Query("""
            select function('date', d.medidoEm), avg(d.valor)
            from DadosSensor d
            where d.sensor.propriedade.id = :propriedadeId
              and d.sensor.tipo = :tipo
              and d.medidoEm >= :inicio
            group by function('date', d.medidoEm)
            """)
    List<Object[]> mediasDiarias(@Param("propriedadeId") Long propriedadeId,
                                 @Param("tipo") Sensor.Tipo tipo,
                                 @Param("inicio") LocalDateTime inicio);

    /** Quantidade de leituras por dia na propriedade, para medir a atividade real. */
    @Query("""
            select function('date', d.medidoEm), count(d)
            from DadosSensor d
            where d.sensor.propriedade.id = :propriedadeId
              and d.medidoEm >= :inicio
            group by function('date', d.medidoEm)
            """)
    List<Object[]> leiturasDiarias(@Param("propriedadeId") Long propriedadeId,
                                   @Param("inicio") LocalDateTime inicio);
}
