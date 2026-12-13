-- ============================================================================
-- Esquema do banco "cineplus" INFERIDO a partir das consultas do projeto desktop.
-- Não veio script SQL no ZIP, então COMPARE com o seu banco: o que importa são os
-- nomes das tabelas e colunas, que precisam ser os mesmos usados nos repositórios JDBC.
-- Se o seu banco já existe e funciona com o desktop, NÃO execute este script nele.
-- ============================================================================
-- CREATE DATABASE cineplus CHARACTER SET utf8mb4;
-- USE cineplus;

CREATE TABLE IF NOT EXISTS Filme (
    idFilme  INT AUTO_INCREMENT PRIMARY KEY,
    titulo   VARCHAR(150) NOT NULL,
    genero   VARCHAR(60),
    duracao  VARCHAR(30)
);

CREATE TABLE IF NOT EXISTS Sessao (
    idsessao  INT AUTO_INCREMENT PRIMARY KEY,
    id_filme  INT NOT NULL,
    id_sala   INT NOT NULL,
    data_hora VARCHAR(30) NOT NULL,            -- no desktop é gravado o texto "14:00" (TIME também funciona)
    status    VARCHAR(30) NOT NULL DEFAULT 'Disponível',   -- 'Cancelada' é usado pelo cancelamento
    FOREIGN KEY (id_filme) REFERENCES Filme (idFilme)
);

CREATE TABLE IF NOT EXISTS Assento (
    idAssento      INT AUTO_INCREMENT PRIMARY KEY,
    id_sala        INT NOT NULL,
    numero_assento INT NOT NULL,
    fila           VARCHAR(5) NOT NULL
);

CREATE TABLE IF NOT EXISTS Produto (
    idproduto INT AUTO_INCREMENT PRIMARY KEY,
    nome      VARCHAR(80) NOT NULL,
    preco     DECIMAL(10,2) NOT NULL
);

CREATE TABLE IF NOT EXISTS Estoque (
    idestoque       INT AUTO_INCREMENT PRIMARY KEY,
    id_produto      INT NOT NULL,
    quantidade_atual INT NOT NULL,
    FOREIGN KEY (id_produto) REFERENCES Produto (idproduto)
);

CREATE TABLE IF NOT EXISTS Venda (
    idvenda          INT AUTO_INCREMENT PRIMARY KEY,
    data_hora_venda  DATETIME NOT NULL,
    valor_total      DECIMAL(10,2) NOT NULL,
    status_pagamento VARCHAR(60) NOT NULL
);

CREATE TABLE IF NOT EXISTS Ingresso (
    idingresso INT AUTO_INCREMENT PRIMARY KEY,
    id_sessao  INT NOT NULL,
    id_venda   INT NOT NULL,
    id_assento INT NOT NULL,
    qr_code    BLOB,
    status     VARCHAR(30) NOT NULL,           -- 'Validado' (gravado na venda) ou 'Ativo'
    FOREIGN KEY (id_sessao)  REFERENCES Sessao (idsessao),
    FOREIGN KEY (id_venda)   REFERENCES Venda (idvenda),
    FOREIGN KEY (id_assento) REFERENCES Assento (idAssento)
);

CREATE TABLE IF NOT EXISTS Item_venda (
    iditem     INT AUTO_INCREMENT PRIMARY KEY,
    id_venda   INT NOT NULL,
    tipo_item  VARCHAR(100) NOT NULL,
    quantidade INT NOT NULL,
    id_produto INT NOT NULL,
    FOREIGN KEY (id_venda)   REFERENCES Venda (idvenda),
    FOREIGN KEY (id_produto) REFERENCES Produto (idproduto)
);

-- Cardápio usado pelo desktop (os preços antes estavam fixos na tela de lanches).
-- O núcleo agora LÊ o preço desta tabela: confira se os valores do seu banco estão corretos.
INSERT INTO Produto (nome, preco) VALUES
    ('Pipoca Grande', 20.00),
    ('Pipoca Média',  15.00),
    ('Refri Grande',  10.00),
    ('Refri Médio',    7.00);

INSERT INTO Estoque (id_produto, quantidade_atual)
    SELECT idproduto, 50 FROM Produto;
