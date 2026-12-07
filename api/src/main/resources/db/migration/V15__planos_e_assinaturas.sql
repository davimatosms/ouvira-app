-- Planos pagos e cobrança (Stripe). O plano Grátis não tem assinatura: quem não tem assinatura ativa é Grátis.
-- O catálogo (preços, minutos, direitos) fica no código (enum Plan) e na configuração; aqui só o que muda por cliente.

-- Uma assinatura por dono: pessoa (Pro) ou equipe (Equipe e Empresa, cobradas por licença).
CREATE TABLE subscription (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_type              TEXT        NOT NULL CHECK (owner_type IN ('USER', 'TEAM')),
    owner_id                BIGINT      NOT NULL,
    plan                    TEXT        NOT NULL CHECK (plan IN ('FREE', 'PRO', 'EQUIPE', 'EMPRESA')),
    billing_interval        TEXT        NOT NULL CHECK (billing_interval IN ('mensal', 'anual')),
    status                  TEXT        NOT NULL CHECK (status IN ('incompleta', 'ativa', 'em_atraso', 'cancelada')),
    seats                   INTEGER     NOT NULL DEFAULT 1 CHECK (seats >= 1),
    provider                TEXT        NOT NULL,
    stripe_customer_id      TEXT,
    stripe_subscription_id  TEXT UNIQUE,
    cancel_at_period_end    BOOLEAN     NOT NULL DEFAULT FALSE,
    current_period_end      TIMESTAMPTZ,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- No máximo uma assinatura em vigor por dono (as canceladas ficam de histórico).
CREATE UNIQUE INDEX uq_subscription_owner_vigente ON subscription (owner_type, owner_id) WHERE status <> 'cancelada';
CREATE INDEX idx_subscription_customer ON subscription (stripe_customer_id);

-- Licença de uma assinatura de equipe entregue a um membro. Quem tem licença usa o plano da equipe.
CREATE TABLE seat_assignment (
    team_id      BIGINT      NOT NULL REFERENCES team (id) ON DELETE CASCADE,
    user_id      BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    assigned_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (team_id, user_id)
);
CREATE INDEX idx_seat_assignment_user ON seat_assignment (user_id);

-- Eventos do gateway já tratados (idempotência: o Stripe reenvia o mesmo evento).
CREATE TABLE billing_event (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    provider      TEXT        NOT NULL,
    external_id   TEXT        NOT NULL,
    type          TEXT        NOT NULL,
    processed_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (provider, external_id)
);

-- Aviso mostrado depois de um rebaixamento que encurtou o prazo do áudio guardado.
ALTER TABLE app_user ADD COLUMN audio_shortened_at TIMESTAMPTZ;
