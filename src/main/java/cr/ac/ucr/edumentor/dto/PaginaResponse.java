package cr.ac.ucr.edumentor.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;


public record PaginaResponse<T>(List<T> contenido, int pagina, int tamano,
                                long totalElementos, int totalPaginas) {

    public static <E, T> PaginaResponse<T> de(Page<E> page, Function<E, T> convertir) {
        return new PaginaResponse<>(
                page.getContent().stream().map(convertir).toList(),
                page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
