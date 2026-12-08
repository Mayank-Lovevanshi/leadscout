CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(200) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE companies (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    name VARCHAR(255) NOT NULL,
    domain VARCHAR(500),
    industry VARCHAR(100),
    location VARCHAR(200),
    description TEXT,
    services TEXT,
    source_url VARCHAR(1000),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_companies_owner FOREIGN KEY (owner_id) REFERENCES users(id)
);
CREATE INDEX idx_company_domain ON companies(domain);

CREATE TABLE leads (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    score INT NOT NULL,
    category VARCHAR(20) NOT NULL,
    status VARCHAR(100) NOT NULL,
    evidence TEXT,
    insights TEXT,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_leads_owner FOREIGN KEY (owner_id) REFERENCES users(id),
    CONSTRAINT fk_leads_company FOREIGN KEY (company_id) REFERENCES companies(id)
);
CREATE INDEX idx_lead_owner ON leads(owner_id);
CREATE INDEX idx_lead_score ON leads(score);

CREATE TABLE search_runs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    criteria VARCHAR(1000) NOT NULL,
    status VARCHAR(30) NOT NULL,
    discovered_count INT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_search_owner FOREIGN KEY (owner_id) REFERENCES users(id)
);

CREATE TABLE outreach_drafts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    lead_id BIGINT NOT NULL,
    subject VARCHAR(500),
    body TEXT,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_outreach_lead FOREIGN KEY (lead_id) REFERENCES leads(id)
);

CREATE TABLE rag_chunks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    source_url VARCHAR(100) NOT NULL,
    content TEXT NOT NULL,
    chunk_hash VARCHAR(500),
    embedding_json TEXT,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_rag_owner FOREIGN KEY (owner_id) REFERENCES users(id),
    CONSTRAINT fk_rag_company FOREIGN KEY (company_id) REFERENCES companies(id)
);
CREATE INDEX idx_rag_company ON rag_chunks(company_id);
CREATE INDEX idx_rag_owner ON rag_chunks(owner_id);

CREATE TABLE agent_execution_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    agent_name VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL,
    lead_id BIGINT,
    message TEXT,
    started_at TIMESTAMP NOT NULL,
    completed_at TIMESTAMP,
    CONSTRAINT fk_agent_owner FOREIGN KEY (owner_id) REFERENCES users(id)
);
