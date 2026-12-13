package cineplus.service;

import cineplus.exception.NegocioException;
import cineplus.model.Assento;
import cineplus.model.Carrinho;
import cineplus.model.Produto;
import cineplus.model.Sessao;
import cineplus.repository.EstoqueRepository;
import cineplus.repository.ProdutoRepository;
import cineplus.repository.SessaoRepository;

public class CarrinhoService {

    private final SessaoRepository sessoes;
    private final ProdutoRepository produtos;
    private final EstoqueRepository estoque;
    private final AssentoService assentos;

    public CarrinhoService(SessaoRepository sessoes, ProdutoRepository produtos,
                           EstoqueRepository estoque, AssentoService assentos) {
        this.sessoes = sessoes;
        this.produtos = produtos;
        this.estoque = estoque;
        this.assentos = assentos;
    }
    public Carrinho novoCarrinho(int idSessao) {
        Sessao sessao = sessoes.buscarPorId(idSessao)
            .orElseThrow(() -> new NegocioException("Sessão não encontrada: " + idSessao));
        if (sessao.estaCancelada()) {
            throw new NegocioException("Esta sessão foi cancelada.");
        }
        return new Carrinho(sessao);
    }
    public Carrinho novoCarrinhoSomenteLanches() {
        return new Carrinho(null);
    }
    public void selecionarAssento(Carrinho carrinho, Assento assento) {
        if (carrinho.getSessao() == null) {
            throw new NegocioException("Selecione uma sessão antes de escolher assentos.");
        }
        if (carrinho.contemAssento(assento)) {
            return;
        }
        assentos.validarDisponivel(carrinho.getSessao().id(), assento);
        carrinho.adicionarAssento(assento);
    }
    public void liberarAssento(Carrinho carrinho, Assento assento) {
        carrinho.removerAssento(assento);
    }
    public void adicionarProduto(Carrinho carrinho, String nomeProduto) {
        Produto produto = buscarProduto(nomeProduto);
        int quantidadeDesejada = carrinho.quantidadeDe(produto) + 1;
        if (estoque.quantidadeDisponivel(produto.id()) < quantidadeDesejada) {
            throw new NegocioException("Estoque insuficiente para " + produto.nome() + "!");
        }
        carrinho.adicionarProduto(produto);
    }
    public void removerProduto(Carrinho carrinho, String nomeProduto) {
        carrinho.removerProduto(buscarProduto(nomeProduto));
    }
    private Produto buscarProduto(String nome) {
        return produtos.buscarPorNome(nome)
            .orElseThrow(() -> new NegocioException("Produto não encontrado: " + nome));
    }
}
