package com.example.nfse.api;

import com.example.nfe.api.dto.ErrorResponse;
import com.example.nfse.application.NfseCancelamentoService;
import com.example.nfse.application.NfseConsultaService;
import com.example.nfse.application.NfseEmissaoService;
import com.example.nfse.application.NfseXmlService;
import com.example.nfse.transmission.NfseSefinClient;
import com.example.nfse.domain.Dps;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /api/v1/nfse/xml} (NFSE-04): recebe o JSON canônico do
 * contrato registrado em {@code docs/fiscal/nfse-escopo.md} §6.9 e devolve
 * o XML da DPS gerado e validado. Sem assinar, sem transmitir, sem
 * persistir. Prestador, versão do leiaute e ambiente vêm da configuração
 * do servidor — nunca do payload.
 */
@RestController
@RequestMapping("/api/v1/nfse")
public class NfseXmlController {

    private final NfseXmlService service;
    private final NfseEmissaoService emissaoService;
    private final NfseConsultaService consultaService;
    private final NfseCancelamentoService cancelamentoService;

    public NfseXmlController(NfseXmlService service, NfseEmissaoService emissaoService,
                             NfseConsultaService consultaService,
                             NfseCancelamentoService cancelamentoService) {
        this.service = service;
        this.emissaoService = emissaoService;
        this.consultaService = consultaService;
        this.cancelamentoService = cancelamentoService;
    }

    @Operation(summary = "Gerar o XML da DPS da NFS-e (XML_ONLY)",
            description = "Gera e valida o XML da DPS no leiaute configurado "
                    + "(nfse.layout.version), sem assinar nem transmitir. "
                    + "Prestador e ambiente vêm da configuração do servidor.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "XML gerado e validado contra o XSD"),
            @ApiResponse(responseCode = "400",
                    description = "Validação, campo não suportado, override de versão "
                            + "desabilitado/não suportado ou XML fora do XSD",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/xml")
    public Response gerarXml(
            @Valid @RequestBody Request request,
            @Parameter(description = "Override de versão de leiaute; só funciona se "
                    + "nfse.layout.allow-request-override=true")
            @RequestHeader(value = "X-Nfse-Layout-Version", required = false) String versaoOverride,
            HttpServletRequest httpRequest) {
        rejeitarParametrosDeConfiguracao(httpRequest);
        var resultado = service.gerarXml(
                request.referenciaExterna(),
                pessoa(request.tomador()),
                request.destinatario() == null ? null : pessoa(request.destinatario()),
                servico(request), valores(request), tributacao(request),
                versaoOverride);
        return new Response("XML_GERADO", resultado.referenciaExterna(), resultado.layoutVersion(),
                resultado.ambiente(), resultado.serie(), resultado.numero(), resultado.xml());
    }

    @Operation(summary = "Emitir NFS-e em Produção Restrita (NFSE-08)",
            description = "Mesmo payload canônico do XML_ONLY: gera, assina com o A1 do "
                    + "servidor e transmite para a Sefin Nacional. Exige transmissão "
                    + "habilitada por configuração e header Idempotency-Key. "
                    + "Prestador, certificado, versão e ambiente são do servidor.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "NFS-e autorizada pela Sefin"),
            @ApiResponse(responseCode = "202", description = "Em processamento na Sefin"),
            @ApiResponse(responseCode = "422", description = "DPS rejeitada pela Sefin"),
            @ApiResponse(responseCode = "502", description = "Falha de comunicação; estado incerto")
    })
    @PostMapping("/emissoes")
    public ResponseEntity<ResponseEmissao> emitir(
            @Valid @RequestBody Request request,
            @Parameter(description = "Chave de idempotência da emissão", required = true)
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(value = "X-Nfse-Layout-Version", required = false) String versaoOverride,
            HttpServletRequest httpRequest) {
        rejeitarParametrosDeConfiguracao(httpRequest);
        var resultado = emissaoService.emitir(idempotencyKey, request.referenciaExterna(),
                pessoa(request.tomador()),
                request.destinatario() == null ? null : pessoa(request.destinatario()),
                servico(request), valores(request), tributacao(request), versaoOverride);
        HttpStatus http = switch (resultado.status()) {
            case "AUTORIZADA" -> HttpStatus.CREATED;
            case "EM_PROCESSAMENTO" -> HttpStatus.ACCEPTED;
            case "REJEITADA" -> HttpStatus.UNPROCESSABLE_ENTITY;
            default -> HttpStatus.BAD_GATEWAY;
        };
        return ResponseEntity.status(http).body(new ResponseEmissao(resultado.status(),
                resultado.referenciaExterna(), resultado.layoutVersion(), resultado.ambiente(),
                resultado.serie(), resultado.numero(), resultado.chaveAcesso(), resultado.idDps(),
                resultado.nfseXml(), resultado.httpStatusSefin(), resultado.erros(),
                resultado.alertas()));
    }

    @Operation(summary = "Consultar NFS-e em Produção Restrita (NFSE-09)",
            description = "Consulta pela chave de acesso oficial de 50 posições. "
                    + "Ambiente, versão e certificado são configuração do servidor; "
                    + "parâmetro de consulta desconhecido é rejeitado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "NFS-e encontrada, com XML"),
            @ApiResponse(responseCode = "404", description = "NFS-e não encontrada"),
            @ApiResponse(responseCode = "403", description = "Certificado sem permissão"),
            @ApiResponse(responseCode = "502", description = "Falha de comunicação com a Sefin"),
            @ApiResponse(responseCode = "503", description = "Consulta desligada por configuração")
    })
    @GetMapping("/{chaveAcesso}")
    public ResponseEntity<ResponseConsulta> consultar(
            @PathVariable String chaveAcesso, HttpServletRequest httpRequest) {
        rejeitarParametros(httpRequest);
        return respostaConsulta(consultaService.consultarNfse(chaveAcesso));
    }

    @Operation(summary = "Consultar evento específico da NFS-e (NFSE-09)",
            description = "Consulta por chave, tipo de evento de 6 dígitos e sequencial. "
                    + "A coleção sem tipo/sequencial não é exposta: a Produção Restrita "
                    + "observada responde 405 nesse caminho.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Evento encontrado, com XML"),
            @ApiResponse(responseCode = "404", description = "Evento não encontrado"),
            @ApiResponse(responseCode = "403", description = "Certificado sem permissão"),
            @ApiResponse(responseCode = "502", description = "Falha de comunicação com a Sefin"),
            @ApiResponse(responseCode = "503", description = "Consulta desligada por configuração")
    })
    @GetMapping("/{chaveAcesso}/eventos/{tipoEvento}/{numSeqEvento}")
    public ResponseEntity<ResponseConsulta> consultarEvento(
            @PathVariable String chaveAcesso, @PathVariable String tipoEvento,
            @PathVariable int numSeqEvento, HttpServletRequest httpRequest) {
        rejeitarParametros(httpRequest);
        return respostaConsulta(consultaService.consultarEvento(chaveAcesso, tipoEvento, numSeqEvento));
    }

    @Operation(summary = "Cancelar NFS-e em Produção Restrita (NFSE-10)",
            description = "Registra o evento de cancelamento 101101 assinado com o A1 do "
                    + "servidor. Corpo só com codigoMotivo (1, 2 ou 9) e motivo (15 a 255 "
                    + "caracteres); autor, ambiente, versão e certificado são do servidor. "
                    + "Campo desconhecido ou parâmetro de consulta é rejeitado.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Evento registrado pela Sefin, com XML"),
            @ApiResponse(responseCode = "422", description = "Pedido rejeitado pela Sefin"),
            @ApiResponse(responseCode = "502", description = "Falha de comunicação; estado incerto"),
            @ApiResponse(responseCode = "503", description = "Cancelamento desligado por configuração")
    })
    @PostMapping("/{chaveAcesso}/cancelamentos")
    public ResponseEntity<ResponseCancelamento> cancelar(
            @PathVariable String chaveAcesso,
            @Valid @RequestBody RequestCancelamento request,
            HttpServletRequest httpRequest) {
        rejeitarParametros(httpRequest);
        var resultado = cancelamentoService.cancelar(
                chaveAcesso, request.codigoMotivo(), request.motivo());
        HttpStatus http = switch (resultado.status()) {
            case "REGISTRADO" -> HttpStatus.CREATED;
            case "REJEITADO" -> HttpStatus.UNPROCESSABLE_ENTITY;
            default -> HttpStatus.BAD_GATEWAY;
        };
        return ResponseEntity.status(http).body(new ResponseCancelamento(resultado.status(),
                resultado.layoutVersion(), resultado.ambiente(), resultado.chaveAcesso(),
                resultado.tipoEvento(), resultado.eventoXml(), resultado.httpStatusSefin(),
                resultado.erros(), resultado.alertas()));
    }

    private ResponseEntity<ResponseConsulta> respostaConsulta(NfseConsultaService.Resultado resultado) {
        HttpStatus http = switch (resultado.status()) {
            case "ENCONTRADA" -> HttpStatus.OK;
            case "NAO_ENCONTRADA" -> HttpStatus.NOT_FOUND;
            case "SEM_PERMISSAO" -> HttpStatus.FORBIDDEN;
            default -> HttpStatus.BAD_GATEWAY;
        };
        return ResponseEntity.status(http).body(new ResponseConsulta(resultado.status(),
                resultado.layoutVersion(), resultado.ambiente(), resultado.chaveAcesso(),
                resultado.idDps(), resultado.nfseXml(), resultado.eventos(),
                resultado.httpStatusSefin(), resultado.erros(), resultado.alertas()));
    }

    private static void rejeitarParametros(HttpServletRequest httpRequest) {
        if (!httpRequest.getParameterMap().isEmpty()) {
            throw new IllegalArgumentException(
                    "Consulta não aceita parâmetro; ambiente e versão são configuração do servidor");
        }
    }

    /** Transmissão/assinatura não configurada: 503 explícito, nunca 500 genérico. */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> naoConfigurado(IllegalStateException ex,
                                                        HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ErrorResponse(
                java.time.OffsetDateTime.now(), HttpStatus.SERVICE_UNAVAILABLE.value(),
                ex.getMessage(), request.getRequestURI(), List.of()));
    }

    private static void rejeitarParametrosDeConfiguracao(HttpServletRequest httpRequest) {
        for (String parametro : httpRequest.getParameterMap().keySet()) {
            if (parametro.equalsIgnoreCase("ambiente") || parametro.equalsIgnoreCase("layoutVersion")
                    || parametro.equalsIgnoreCase("versaoLayout")) {
                throw new IllegalArgumentException(
                        "Ambiente e versão de leiaute são configuração do servidor, não parâmetro da requisição");
            }
        }
    }

    private static Dps.Servico servico(Request request) {
        return new Dps.Servico(request.servico().codigoTributacaoNacional(),
                request.servico().codigoTributacaoMunicipal(), request.servico().descricao(),
                request.servico().codigoMunicipioPrestacao(), request.servico().dataPrestacao());
    }

    private static Dps.Valores valores(Request request) {
        return new Dps.Valores(request.valores().valorServico(),
                request.valores().descontoIncondicionado(), request.valores().valorDeducoes());
    }

    private static Dps.Tributacao tributacao(Request request) {
        return new Dps.Tributacao(
                new Dps.Tributacao.Iss(request.tributacao().iss().retido(),
                        request.tributacao().iss().aliquota()),
                ibsCbs(request.tributacao().ibsCbs()),
                request.tributacao().pisCofins() == null ? null
                        : new Dps.Tributacao.PisCofins(request.tributacao().pisCofins().cst(),
                                request.tributacao().pisCofins().valorPis(),
                                request.tributacao().pisCofins().valorCofins()));
    }

    private static Dps.Tomador pessoa(Request.Tomador pessoa) {
        return new Dps.Tomador(pessoa.tipoDocumento(), pessoa.documento(), pessoa.nome(), pessoa.email());
    }

    private static Dps.Tributacao.IbsCbs ibsCbs(Request.Tributacao.IbsCbs ibsCbs) {
        if (ibsCbs == null) {
            return null;
        }
        var detalhe = ibsCbs.detalhe();
        return new Dps.Tributacao.IbsCbs(ibsCbs.cst(), ibsCbs.cClassTrib(),
                ibsCbs.codigoIndicadorOperacao(), ibsCbs.usoConsumoPessoal(),
                detalhe == null ? null : new Dps.Tributacao.IbsCbs.Detalhe(
                        detalhe.codigoCreditoPresumido(),
                        detalhe.tributacaoRegular() == null ? null
                                : new Dps.Tributacao.IbsCbs.Detalhe.TributacaoRegular(
                                        detalhe.tributacaoRegular().cst(),
                                        detalhe.tributacaoRegular().cClassTrib()),
                        detalhe.diferimento() == null ? null
                                : new Dps.Tributacao.IbsCbs.Detalhe.Diferimento(
                                        detalhe.diferimento().percentualUf(),
                                        detalhe.diferimento().percentualMunicipio(),
                                        detalhe.diferimento().percentualCbs())));
    }

    public record Response(String status, String referenciaExterna, String layoutVersion,
                           String ambiente, String serie, long numero, String xml) {
    }

    public record ResponseConsulta(String status, String layoutVersion, String ambiente,
                                   String chaveAcesso, String idDps, String nfseXml,
                                   List<NfseSefinClient.Evento> eventos, int httpStatusSefin,
                                   List<NfseSefinClient.Mensagem> erros,
                                   List<NfseSefinClient.Mensagem> alertas) {
    }

    public record ResponseEmissao(String status, String referenciaExterna, String layoutVersion,
                                  String ambiente, String serie, long numero, String chaveAcesso,
                                  String idDps, String nfseXml, int httpStatusSefin,
                                  List<NfseSefinClient.Mensagem> erros,
                                  List<NfseSefinClient.Mensagem> alertas) {
    }

    public record ResponseCancelamento(String status, String layoutVersion, String ambiente,
                                       String chaveAcesso, String tipoEvento, String eventoXml,
                                       int httpStatusSefin,
                                       List<NfseSefinClient.Mensagem> erros,
                                       List<NfseSefinClient.Mensagem> alertas) {
    }

    /** Corpo do cancelamento: só código e motivo; o resto é do servidor. */
    @JsonIgnoreProperties(ignoreUnknown = false)
    public record RequestCancelamento(
            @NotBlank @Pattern(regexp = "[129]") String codigoMotivo,
            @NotBlank @Size(min = 15, max = 255) String motivo) {
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public record Request(
            @NotBlank String referenciaExterna,
            @NotNull @Valid Tomador tomador,
            @Valid Tomador destinatario,
            @NotNull @Valid Servico servico,
            @NotNull @Valid Valores valores,
            @NotNull @Valid Tributacao tributacao) {

        @JsonIgnoreProperties(ignoreUnknown = false)
        public record Tomador(
                @NotNull Dps.TipoDocumento tipoDocumento,
                @NotBlank String documento,
                @NotBlank String nome,
                @Email String email) {
        }

        @JsonIgnoreProperties(ignoreUnknown = false)
        public record Servico(
                @NotBlank @Pattern(regexp = "\\d{6}") String codigoTributacaoNacional,
                @Pattern(regexp = "\\d{3}") String codigoTributacaoMunicipal,
                @NotBlank String descricao,
                @NotBlank @Pattern(regexp = "\\d{7}") String codigoMunicipioPrestacao,
                @NotNull LocalDate dataPrestacao) {
        }

        @JsonIgnoreProperties(ignoreUnknown = false)
        public record Valores(
                @NotNull @Positive BigDecimal valorServico,
                @PositiveOrZero BigDecimal descontoIncondicionado,
                @PositiveOrZero BigDecimal valorDeducoes) {
        }

        @JsonIgnoreProperties(ignoreUnknown = false)
        public record Tributacao(@NotNull @Valid Iss iss, @Valid IbsCbs ibsCbs,
                                 @Valid PisCofins pisCofins) {

            @JsonIgnoreProperties(ignoreUnknown = false)
            public record Iss(
                    @NotNull Boolean retido,
                    @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal aliquota) {
            }

            /** Grupo opcional (P7): presente só quando informado. */
            @JsonIgnoreProperties(ignoreUnknown = false)
            public record PisCofins(
                    @NotBlank @Pattern(regexp = "\\d{2}") String cst,
                    @NotNull @PositiveOrZero BigDecimal valorPis,
                    @NotNull @PositiveOrZero BigDecimal valorCofins) {
            }

            @JsonIgnoreProperties(ignoreUnknown = false)
            public record IbsCbs(
                    @NotBlank @Pattern(regexp = "\\d{3}") String cst,
                    @NotBlank @Pattern(regexp = "\\d{6}") String cClassTrib,
                    @Pattern(regexp = "\\d{6}") String codigoIndicadorOperacao,
                    Boolean usoConsumoPessoal,
                    @Valid Detalhe detalhe) {

                @JsonIgnoreProperties(ignoreUnknown = false)
                public record Detalhe(
                        @Pattern(regexp = "\\d{2}") String codigoCreditoPresumido,
                        @Valid TributacaoRegular tributacaoRegular,
                        @Valid Diferimento diferimento) {

                    @JsonIgnoreProperties(ignoreUnknown = false)
                    public record TributacaoRegular(
                            @NotBlank @Pattern(regexp = "\\d{3}") String cst,
                            @NotBlank @Pattern(regexp = "\\d{6}") String cClassTrib) {
                    }

                    @JsonIgnoreProperties(ignoreUnknown = false)
                    public record Diferimento(
                            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal percentualUf,
                            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal percentualMunicipio,
                            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal percentualCbs) {
                    }
                }
            }
        }
    }
}
