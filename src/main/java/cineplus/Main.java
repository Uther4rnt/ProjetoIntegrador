package cineplus;

import cineplus.config.Configuracao;
import cineplus.exception.PersistenciaException;
import cineplus.jdbc.ConexaoJdbc;
import cineplus.jdbc.JdbcAssentoRepository;
import cineplus.jdbc.JdbcEstoqueRepository;
import cineplus.jdbc.JdbcVendaRepository;
import cineplus.model.Assento;
import cineplus.model.Carrinho;
import cineplus.model.Filme;
import cineplus.model.FormaPagamento;
import cineplus.model.ItemVenda;
import cineplus.model.Produto;
import cineplus.model.ResumoPreco;
import cineplus.model.ResumoVenda;
import cineplus.model.Sessao;
import cineplus.model.Venda;
import cineplus.service.AutenticacaoService;
import cineplus.teste.BancoEmMemoria;
import cineplus.teste.ConexaoFalsa;
import cineplus.teste.TesteBanco;
import cineplus.teste.TransacaoEmMemoria;
import cineplus.teste.Verificador;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
public class Main {
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-06-08T18:00:00Z"),
        ZoneId.of("America/Sao_Paulo"));

    private static final Verificador V = new Verificador();

    public static void main(String[] args) {
        System.out.println("=== Testes do cineplus-core (repositórios em memória) ===");

        testarAssento();
        testarPreco();
        testarCarrinho();
        testarVenda();
        testarRelatorio();
        testarSessoes();
        testarEstoque();
        testarAutenticacao();
        testarTransacaoJdbc();

        if (Arrays.asList(args).contains("--banco")) {
            TesteBanco.executar(Contexto.jdbc(new Configuracao()), V);
        }

        System.out.printf("%nResultado: %d OK, %d falha(s)%n", V.ok(), V.falhas());
        System.exit(V.falhas() == 0 ? 0 : 1);
    }
private static Contexto novoContexto(BancoEmMemoria banco, TransacaoEmMemoria transacao) {
        return new Contexto(transacao, banco, banco, banco, banco, banco, banco, RELOGIO, "admin", "1234");
    }
    private static BancoEmMemoria bancoPadrao() {
        BancoEmMemoria banco = new BancoEmMemoria();
        banco.cadastrarProduto("Pipoca Grande", "20.00", 10);
        banco.cadastrarProduto("Pipoca Média", "15.00", 10);
        banco.cadastrarProduto("Refri Grande", "10.00", 10);
        banco.cadastrarProduto("Refri Médio", "7.00", 10);
        banco.cadastrarSessao("Duna", 2, "19:00");
        return banco;
    }

    private static int idDaSessaoPadrao(BancoEmMemoria banco) {
        return banco.listarAtivas().get(0).id();
    }
    private static void testarAssento() {
        System.out.println("\n== Assento ==");
        V.igual("'a1' e ' A1 ' viram o mesmo assento", Assento.parse("a1"), Assento.parse(" A1 "));
        V.igual("código normalizado em maiúsculas", "B12", Assento.parse("b12").codigo());
        V.esperaNegocio("'1a' é inválido", "inválido", () -> Assento.parse("1a"));
        V.esperaNegocio("null é inválido", "inválido", () -> Assento.parse(null));
    }

    private static void testarPreco() {
        System.out.println("\n== Preço (2 ingressos + 1 pipoca grande = R$ 90,00) ==");
        BancoEmMemoria banco = bancoPadrao();
        Contexto ctx = novoContexto(banco, new TransacaoEmMemoria());

        Carrinho carrinho = ctx.carrinhos().novoCarrinho(idDaSessaoPadrao(banco));
        ctx.carrinhos().selecionarAssento(carrinho, Assento.parse("a1"));
        ctx.carrinhos().selecionarAssento(carrinho, Assento.parse("a2"));
        ctx.carrinhos().adicionarProduto(carrinho, "Pipoca Grande");

        ResumoPreco resumo = ctx.precos().calcular(carrinho);
        V.igual("ingressos (2 x 35,00)", "70.00", resumo.ingressos().toPlainString());
        V.igual("lanches (1 x 20,00)", "20.00", resumo.lanches().toPlainString());
        V.igual("total", "90.00", resumo.total().toPlainString());
    }

    private static void testarCarrinho() {
        System.out.println("\n== Carrinho (estoque e assentos) ==");
        BancoEmMemoria banco = bancoPadrao();
        banco.cadastrarProduto("Bala", "5.00", 2);
        Contexto ctx = novoContexto(banco, new TransacaoEmMemoria());
        int idSessao = idDaSessaoPadrao(banco);
        Carrinho carrinho = ctx.carrinhos().novoCarrinho(idSessao);

        ctx.carrinhos().adicionarProduto(carrinho, "Bala");
        ctx.carrinhos().adicionarProduto(carrinho, "Bala");
        V.esperaNegocio("3ª bala com estoque 2 é bloqueada", "Estoque insuficiente",
            () -> ctx.carrinhos().adicionarProduto(carrinho, "Bala"));
        ctx.carrinhos().removerProduto(carrinho, "Bala");
        V.igual("remover reduz a quantidade para 1", 1,
            carrinho.getItens().get(0).quantidade());
        V.esperaNegocio("produto inexistente", "Produto não encontrado",
            () -> ctx.carrinhos().adicionarProduto(carrinho, "Lagosta"));

        banco.ocupar(idSessao, Assento.parse("A3"));
        V.esperaNegocio("assento ocupado não pode ser escolhido", "ocupado",
            () -> ctx.carrinhos().selecionarAssento(carrinho, Assento.parse("a3")));
        ctx.carrinhos().selecionarAssento(carrinho, Assento.parse("a4"));
        V.igual("assento livre foi adicionado", 1, carrinho.getAssentos().size());
        ctx.carrinhos().liberarAssento(carrinho, Assento.parse("a4"));
        V.igual("assento liberado saiu do carrinho", 0, carrinho.getAssentos().size());
        V.esperaNegocio("sessão inexistente", "não encontrada", () -> ctx.carrinhos().novoCarrinho(999));
    }

    private static void testarVenda() {
        System.out.println("\n== Venda ==");
        BancoEmMemoria banco = bancoPadrao();
        TransacaoEmMemoria transacao = new TransacaoEmMemoria();
        Contexto ctx = novoContexto(banco, transacao);
        int idSessao = idDaSessaoPadrao(banco);
        Carrinho carrinho = ctx.carrinhos().novoCarrinho(idSessao);
        ctx.carrinhos().selecionarAssento(carrinho, Assento.parse("a1"));
        ctx.carrinhos().selecionarAssento(carrinho, Assento.parse("a2"));
        ctx.carrinhos().adicionarProduto(carrinho, "Pipoca Grande");
        ctx.carrinhos().adicionarProduto(carrinho, "Refri Médio");
        ctx.carrinhos().adicionarProduto(carrinho, "Refri Médio");

        Venda venda = ctx.vendas().finalizar(carrinho, FormaPagamento.PIX);
        V.verificar("venda recebeu id", venda.getId() != null);
        V.igual("total = 70 + 20 + 14", "104.00", venda.getValorTotal().toPlainString());
        V.igual("status gravado como no desktop", "Finalizado (Pix)", venda.getStatusPagamento());
        V.igual("estoque da pipoca grande baixou", 9, banco.quantidadeEmEstoque("Pipoca Grande"));
        V.igual("estoque do refri médio baixou", 8, banco.quantidadeEmEstoque("Refri Médio"));
        V.verificar("assentos vendidos agora aparecem como ocupados",
            ctx.assentos().listarOcupados(idSessao).containsAll(
                java.util.List.of(Assento.parse("A1"), Assento.parse("A2"))));
        V.igual("tudo ocorreu em 1 transação", 1, transacao.execucoes());
        
        Carrinho vazio = ctx.carrinhos().novoCarrinho(idSessao);
        V.esperaNegocio("carrinho vazio", "vazio", () -> ctx.vendas().finalizar(vazio, FormaPagamento.PIX));
        Carrinho semPagamento = ctx.carrinhos().novoCarrinhoSomenteLanches();
        ctx.carrinhos().adicionarProduto(semPagamento, "Pipoca Média");
        V.esperaNegocio("sem forma de pagamento", "forma de pagamento",
            () -> ctx.vendas().finalizar(semPagamento, null));
        BancoEmMemoria bancoFalha = bancoPadrao();
        Contexto ctxFalha = novoContexto(bancoFalha, new TransacaoEmMemoria());
        Carrinho c = ctxFalha.carrinhos().novoCarrinhoSomenteLanches();
        ctxFalha.carrinhos().adicionarProduto(c, "Pipoca Grande");
        bancoFalha.falharAoSalvarVenda = true;
        boolean lancou = false;
        try {
            ctxFalha.vendas().finalizar(c, FormaPagamento.DINHEIRO);
        } catch (PersistenciaException e) {
            lancou = true;
        }
        V.verificar("falha de banco propaga PersistenciaException", lancou);
        V.igual("estoque intacto após falha", 10, bancoFalha.quantidadeEmEstoque("Pipoca Grande"));
        V.igual("nenhuma venda gravada após falha", 0, bancoFalha.vendas().size());

        BancoEmMemoria bancoEstoque = bancoPadrao();
        Contexto ctxEstoque = novoContexto(bancoEstoque, new TransacaoEmMemoria());
        Carrinho c2 = ctxEstoque.carrinhos().novoCarrinhoSomenteLanches();
        ctxEstoque.carrinhos().adicionarProduto(c2, "Pipoca Grande");
        ctxEstoque.carrinhos().adicionarProduto(c2, "Pipoca Grande");
        bancoEstoque.definirQuantidade(bancoEstoque.buscarPorNome("Pipoca Grande").get().id(), 1);
        V.esperaNegocio("estoque reconferido ao finalizar", "Estoque insuficiente",
            () -> ctxEstoque.vendas().finalizar(c2, FormaPagamento.CREDITO));
        V.igual("nenhuma venda gravada (estoque)", 0, bancoEstoque.vendas().size());

        // 5) outro cliente comprou o assento antes
        BancoEmMemoria bancoAssento = bancoPadrao();
        Contexto ctxAssento = novoContexto(bancoAssento, new TransacaoEmMemoria());
        int idS = idDaSessaoPadrao(bancoAssento);
        Carrinho c3 = ctxAssento.carrinhos().novoCarrinho(idS);
        ctxAssento.carrinhos().selecionarAssento(c3, Assento.parse("b5"));
        bancoAssento.ocupar(idS, Assento.parse("B5"));
        V.esperaNegocio("assento reconferido ao finalizar", "ocupado",
            () -> ctxAssento.vendas().finalizar(c3, FormaPagamento.DEBITO));
    }

    private static void testarRelatorio() {
        System.out.println("\n== Relatório de vendas ==");
        BancoEmMemoria banco = bancoPadrao();
        Contexto ctx = novoContexto(banco, new TransacaoEmMemoria());

        Carrinho comIngresso = ctx.carrinhos().novoCarrinho(idDaSessaoPadrao(banco));
        ctx.carrinhos().selecionarAssento(comIngresso, Assento.parse("a2"));
        ctx.carrinhos().selecionarAssento(comIngresso, Assento.parse("a1"));
        ctx.vendas().finalizar(comIngresso, FormaPagamento.CREDITO);

        Carrinho soLanche = ctx.carrinhos().novoCarrinhoSomenteLanches();
        ctx.carrinhos().adicionarProduto(soLanche, "Refri Grande");
        ctx.vendas().finalizar(soLanche, FormaPagamento.DINHEIRO);

        java.util.List<ResumoVenda> linhas = ctx.relatorio().listarVendas();
        V.igual("2 vendas listadas", 2, linhas.size());
        V.igual("mais recente primeiro: só lanches", "Apenas Lanches", linhas.get(0).descricaoSessao());
        V.igual("assentos sem sessão", "-", linhas.get(0).assentosTexto());
        V.igual("descrição da sessão", "Duna (19:00) - Sala 02", linhas.get(1).descricaoSessao());
        V.igual("assentos como no desktop", "A2, A1", linhas.get(1).assentosTexto());
    }

    private static void testarSessoes() {
        System.out.println("\n== Sessões (cadastro e cancelamento) ==");
        BancoEmMemoria banco = new BancoEmMemoria();
        TransacaoEmMemoria transacao = new TransacaoEmMemoria();
        Contexto ctx = novoContexto(banco, transacao);

        Sessao futura = ctx.sessoes().cadastrarFilmeComSessao("Duna", "Ficção", "155 min", "Sala 02", "19:00");
        V.verificar("sessão cadastrada recebeu id", futura.id() != null);
        V.igual("sala lida do texto 'Sala 02'", 2, futura.sala());
        V.igual("horário", "19:00", futura.horario().toString());
        V.igual("status inicial", Sessao.STATUS_DISPONIVEL, futura.status());
        V.igual("filme e sessão em 1 transação", 1, transacao.execucoes());
        V.igual("rótulo da sala 10 (antes saía 'Sala 010')", "Sala 10",
            new Sessao(1, futura.filme(), 10, futura.horario(), Sessao.STATUS_DISPONIVEL).rotuloSala());

        V.esperaNegocio("título vazio", "título", () ->
            ctx.sessoes().cadastrarFilmeComSessao("  ", "Ficção", "100", "Sala 01", "14:00"));
        V.esperaNegocio("horário inválido", "Horário inválido", () ->
            ctx.sessoes().cadastrarFilmeComSessao("X", "Y", "100", "Sala 01", "25:99"));
        V.esperaNegocio("sala inválida", "Sala inválida", () ->
            ctx.sessoes().cadastrarFilmeComSessao("X", "Y", "100", "Sala", "14:00"));

        Sessao iniciada = ctx.sessoes().cadastrarFilmeComSessao("Matrix", "Ação", "136 min", "Sala 01", "14:00");
        V.esperaNegocio("não cancela sessão já iniciada (14:00 < 15:00)", "já iniciadas",
            () -> ctx.sessoes().cancelarSessao(iniciada.id()));

        ctx.sessoes().cancelarSessao(futura.id());
        V.igual("sessão futura foi cancelada", Sessao.STATUS_CANCELADA,
            banco.buscarPorId(futura.id()).get().status());
        V.igual("sessão cancelada some da listagem", 1, ctx.sessoes().listarSessoes().size());
        V.esperaNegocio("cancelar de novo", "já foi cancelada", () -> ctx.sessoes().cancelarSessao(futura.id()));
        V.esperaNegocio("cancelar inexistente", "não encontrada", () -> ctx.sessoes().cancelarSessao(999));
    }

    private static void testarEstoque() {
        System.out.println("\n== Estoque ==");
        BancoEmMemoria banco = bancoPadrao();
        Contexto ctx = novoContexto(banco, new TransacaoEmMemoria());
        int idPipoca = banco.buscarPorNome("Pipoca Grande").get().id();

        V.igual("4 produtos listados", 4, ctx.estoque().listar().size());
        V.esperaNegocio("quantidade negativa", "negativa", () -> ctx.estoque().definirQuantidade(idPipoca, -1));
        ctx.estoque().definirQuantidade(idPipoca, 7);
        V.igual("quantidade atualizada", 7, banco.quantidadeEmEstoque("Pipoca Grande"));
        V.esperaNegocio("produto sem estoque cadastrado", "sem registro", () -> ctx.estoque().definirQuantidade(999, 1));
    }
    private static void testarTransacaoJdbc() {
        System.out.println("\n== Transação JDBC (conexão simulada) ==");

        ConexaoFalsa ok = new ConexaoFalsa();
        ConexaoJdbc conexaoOk = new ConexaoJdbc(ok.fabrica());
        JdbcEstoqueRepository estoqueOk = new JdbcEstoqueRepository(conexaoOk);
        conexaoOk.executarSemRetorno(() -> {
            estoqueOk.baixar(1, 2);
            estoqueOk.baixar(2, 1);
        });
        V.igual("2 operações compartilharam 1 conexão", 1, ok.conexoesAbertas());
        V.igual("1 commit", 1, ok.contar("commit"));
        V.igual("nenhum rollback", 0, ok.contar("rollback"));
        V.igual("conexão fechada ao final", 1, ok.contar("close"));
        V.verificar("baixa envia (quantidade, produto, quantidade) = (2, 1, 2)",
            ok.eventos().containsAll(List.of("param 1=2", "param 2=1", "param 3=2")));
        ConexaoFalsa falha = new ConexaoFalsa();
        ConexaoJdbc conexaoFalha = new ConexaoJdbc(falha.fabrica());
        JdbcEstoqueRepository estoqueFalha = new JdbcEstoqueRepository(conexaoFalha);
        V.esperaNegocio("2ª baixa sem estoque lança NegocioException", "Estoque insuficiente",
            () -> conexaoFalha.executarSemRetorno(() -> {
                estoqueFalha.baixar(1, 2);
                falha.setLinhasAfetadas(0);
                estoqueFalha.baixar(2, 99);
            }));
        V.igual("rollback executado", 1, falha.contar("rollback"));
        V.igual("nenhum commit", 0, falha.contar("commit"));
        V.igual("conexão fechada mesmo com falha", 1, falha.contar("close"));

        ConexaoFalsa solta = new ConexaoFalsa();
        JdbcEstoqueRepository estoqueSolto = new JdbcEstoqueRepository(new ConexaoJdbc(solta.fabrica()));
        estoqueSolto.baixar(1, 1);
        estoqueSolto.baixar(1, 1);
        V.igual("2 operações soltas = 2 conexões", 2, solta.conexoesAbertas());
        V.igual("sem transação não há commit", 0, solta.contar("commit"));
        ConexaoFalsa aninhada = new ConexaoFalsa();
        ConexaoJdbc conexaoAninhada = new ConexaoJdbc(aninhada.fabrica());
        conexaoAninhada.executar(() -> conexaoAninhada.executar(() -> "interna"));
        V.igual("aninhada reaproveita a transação externa", 1, aninhada.contar("setAutoCommit(false)"));
        V.igual("um único commit", 1, aninhada.contar("commit"));

        ConexaoFalsa quebrada = new ConexaoFalsa();
        quebrada.setFalharAoPreparar(true);
        boolean convertida = false;
        try {
            new JdbcEstoqueRepository(new ConexaoJdbc(quebrada.fabrica())).listar();
        } catch (PersistenciaException e) {
            convertida = e.getCause() instanceof java.sql.SQLException;
        }
        V.verificar("SQLException é convertida em PersistenciaException", convertida);

        ConexaoFalsa vendaBd = new ConexaoFalsa();
        ConexaoJdbc conexaoVenda = new ConexaoJdbc(vendaBd.fabrica());
        JdbcAssentoRepository assentosJdbc = new JdbcAssentoRepository(conexaoVenda);
        JdbcVendaRepository vendasJdbc = new JdbcVendaRepository(conexaoVenda, assentosJdbc);
        Sessao sessao = new Sessao(7, new Filme(3, "Duna", "Ficção", "155"), 2, LocalTime.of(19, 0),
            Sessao.STATUS_DISPONIVEL);
        Produto pipoca = new Produto(1, "Pipoca Grande", new BigDecimal("20.00"));
        Venda venda = new Venda(LocalDateTime.now(RELOGIO), sessao,
            List.of(Assento.parse("A1"), Assento.parse("A2")), List.of(new ItemVenda(pipoca, 1)),
            FormaPagamento.PIX, new BigDecimal("90.00"));
        vendasJdbc.salvar(venda);
        V.igual("venda inteira em 1 conexão", 1, vendaBd.conexoesAbertas());
        V.igual("venda inteira em 1 commit", 1, vendaBd.contar("commit"));
        V.igual("ordem dos INSERTs",
            List.of("Venda", "Assento", "Ingresso", "Assento", "Ingresso", "Item_venda"),
            vendaBd.tabelasInseridas());
        V.igual("id gerado foi gravado na venda", ConexaoFalsa.CHAVE_GERADA, venda.getId());
    }

    private static void testarAutenticacao() {
        System.out.println("\n== Autenticação ==");
        Contexto ctx = novoContexto(new BancoEmMemoria(), new TransacaoEmMemoria());
        V.verificar("admin/1234 entra", ctx.autenticacao().autenticar("admin", "1234"));
        V.verificar("espaços ao redor são ignorados (como no desktop)", ctx.autenticacao().autenticar(" admin ", " 1234 "));
        V.verificar("senha errada", !ctx.autenticacao().autenticar("admin", "0000"));
        V.verificar("usuário errado", !ctx.autenticacao().autenticar("root", "1234"));
        V.verificar("campos nulos", !ctx.autenticacao().autenticar(null, null));
        V.esperaNegocio("sem credenciais configuradas", "não configuradas",
            () -> new AutenticacaoService(null, null).autenticar("admin", "1234"));
    }
}
