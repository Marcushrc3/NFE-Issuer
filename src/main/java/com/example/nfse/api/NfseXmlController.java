package com.example.nfse.api;

import com.example.nfe.api.dto.ErrorResponse;
import com.example.nfse.application.NfseXmlService;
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
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.LocalDate;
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

    public NfseXmlController(NfseXmlService service) {
        this.service = service;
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
        for (String parametro : httpRequest.getParameterMap().keySet()) {
            if (parametro.equalsIgnoreCase("ambiente") || parametro.equalsIgnoreCase("layoutVersion")
                    || parametro.equalsIgnoreCase("versaoLayout")) {
                throw new IllegalArgumentException(
                        "Ambiente e versão de leiaute são configuração do servidor, não parâmetro da requisição");
            }
        }
        var resultado = service.gerarXml(
                request.referenciaExterna(),
                pessoa(request.tomador()),
                request.destinatario() == null ? null : pessoa(request.destinatario()),
                new Dps.Servico(request.servico().codigoTributacaoNacional(),
                        request.servico().codigoTributacaoMunicipal(), request.servico().descricao(),
                        request.servico().codigoMunicipioPrestacao(), request.servico().dataPrestacao()),
                new Dps.Valores(request.valores().valorServico(), request.valores().descontoIncondicionado(),
                        request.valores().valorDeducoes()),
                new Dps.Tributacao(
                        new Dps.Tributacao.Iss(request.tributacao().iss().retido(),
                                request.tributacao().iss().aliquota()),
                        ibsCbs(request.tributacao().ibsCbs()),
                        request.tributacao().pisCofins() == null ? null
                                : new Dps.Tributacao.PisCofins(request.tributacao().pisCofins().cst(),
                                        request.tributacao().pisCofins().valorPis(),
                                        request.tributacao().pisCofins().valorCofins())),
                versaoOverride);
        return new Response("XML_GERADO", resultado.referenciaExterna(), resultado.layoutVersion(),
                resultado.ambiente(), resultado.serie(), resultado.numero(), resultado.xml());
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
