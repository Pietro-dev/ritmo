package app.ritmo.aplicacaoritmo.repositories.projections;

public interface ResumoSessaoProjection {
    Long getSessoesConcluidas();
    Long getMinutosPlanejados();
    Long getSegundosReais();
}
