-- Shan (2 Kişilik Uçtan Uca Şifreli Sohbet & WebRTC Arama) - Supabase SQL Şeması
-- Bu betiği Supabase Dashboard -> SQL Editor içinde çalıştırın.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. Kullanıcı durumları ve ECDH P-256 açık anahtarları (gerçek ad/parola asla saklanmaz)
CREATE TABLE IF NOT EXISTS public.shan_users (
    user_code TEXT PRIMARY KEY CHECK (user_code IN ('20ss504', '20bs230')),
    public_key_b64 TEXT NOT NULL,
    is_online BOOLEAN NOT NULL DEFAULT FALSE,
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    typing_to TEXT CHECK (typing_to IS NULL OR typing_to IN ('20ss504', '20bs230')),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. Şifreli sohbet mesajları (24 saat sonra otomatik silinir)
CREATE TABLE IF NOT EXISTS public.shan_messages (
    id UUID PRIMARY KEY,
    sender_code TEXT NOT NULL CHECK (sender_code IN ('20ss504', '20bs230')),
    recipient_code TEXT NOT NULL CHECK (recipient_code IN ('20ss504', '20bs230') AND recipient_code <> sender_code),
    message_type TEXT NOT NULL CHECK (message_type IN ('text', 'image', 'video', 'audio', 'file')),
    ciphertext_b64 TEXT NOT NULL,
    iv_b64 TEXT NOT NULL,
    hkdf_salt_b64 TEXT NOT NULL,
    reply_to_id UUID REFERENCES public.shan_messages(id) ON DELETE SET NULL,
    edited_at TIMESTAMPTZ,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    reactions JSONB NOT NULL DEFAULT '{}'::jsonb,
    media_meta_enc_b64 TEXT,
    media_meta_iv_b64 TEXT,
    chunk_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ NOT NULL DEFAULT (NOW() + INTERVAL '24 hours')
);

CREATE INDEX IF NOT EXISTS idx_shan_messages_created_at
    ON public.shan_messages (created_at ASC);

CREATE INDEX IF NOT EXISTS idx_shan_messages_expires_at
    ON public.shan_messages (expires_at);

-- 3. Şifreli medya parçaları (256 KB AES-256-GCM parçaları; yalnızca RAM'de çözülür)
CREATE TABLE IF NOT EXISTS public.shan_media_chunks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id UUID NOT NULL REFERENCES public.shan_messages(id) ON DELETE CASCADE,
    chunk_index INT NOT NULL CHECK (chunk_index >= 0),
    ciphertext_b64 TEXT NOT NULL,
    iv_b64 TEXT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL DEFAULT (NOW() + INTERVAL '24 hours'),
    UNIQUE (message_id, chunk_index)
);

CREATE INDEX IF NOT EXISTS idx_shan_media_chunks_message
    ON public.shan_media_chunks (message_id, chunk_index);

-- 4. WebRTC şifreli arama sinyalleşme tablosu (offer / answer / ice / hangup / reject)
CREATE TABLE IF NOT EXISTS public.shan_call_signals (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    call_id UUID NOT NULL,
    sender_code TEXT NOT NULL CHECK (sender_code IN ('20ss504', '20bs230')),
    recipient_code TEXT NOT NULL CHECK (recipient_code IN ('20ss504', '20bs230') AND recipient_code <> sender_code),
    signal_type TEXT NOT NULL CHECK (signal_type IN ('offer', 'answer', 'ice', 'hangup', 'reject', 'ringing')),
    is_video BOOLEAN NOT NULL DEFAULT FALSE,
    payload_enc_b64 TEXT NOT NULL,
    iv_b64 TEXT NOT NULL,
    hkdf_salt_b64 TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ NOT NULL DEFAULT (NOW() + INTERVAL '1 hour')
);

CREATE INDEX IF NOT EXISTS idx_shan_call_signals_recipient
    ON public.shan_call_signals (recipient_code, created_at ASC);

-- Başlangıç P-256 açık anahtar kayıtları
INSERT INTO public.shan_users (user_code, public_key_b64, is_online)
VALUES
    ('20ss504', 'BPQ7iHnGF/bCv/bBUcvGARBHfsEu1XeKYZoaS3eYV5ci3aS+LJTt3jlHjnmPSWonqJJ+add1q1YXKogHtmzWLpY=', FALSE),
    ('20bs230', 'BLe7ujs1JgG5O9G3+3QApfm/OOP5lkMunGtHOYv4emTjvGpnVL/W0yBvroR+dkdjPEUpoux4KYhbGDu8pm3+1qU=', FALSE)
ON CONFLICT (user_code) DO NOTHING;

-- Realtime UPDATE/DELETE olaylarının tam satır verisini taşıması için
ALTER TABLE public.shan_users REPLICA IDENTITY FULL;
ALTER TABLE public.shan_messages REPLICA IDENTITY FULL;
ALTER TABLE public.shan_call_signals REPLICA IDENTITY FULL;

-- Supabase Realtime yayınına tabloları ekle
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_publication_tables
        WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'shan_users'
    ) THEN
        ALTER PUBLICATION supabase_realtime ADD TABLE public.shan_users;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_publication_tables
        WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'shan_messages'
    ) THEN
        ALTER PUBLICATION supabase_realtime ADD TABLE public.shan_messages;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_publication_tables
        WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'shan_call_signals'
    ) THEN
        ALTER PUBLICATION supabase_realtime ADD TABLE public.shan_call_signals;
    END IF;
END $$;

-- Row Level Security (RLS) politikaları
ALTER TABLE public.shan_users ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.shan_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.shan_media_chunks ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.shan_call_signals ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "shan_users_pair_access" ON public.shan_users;
CREATE POLICY "shan_users_pair_access"
    ON public.shan_users
    FOR ALL
    USING (user_code IN ('20ss504', '20bs230'))
    WITH CHECK (user_code IN ('20ss504', '20bs230'));

DROP POLICY IF EXISTS "shan_messages_pair_access" ON public.shan_messages;
CREATE POLICY "shan_messages_pair_access"
    ON public.shan_messages
    FOR ALL
    USING (
        sender_code IN ('20ss504', '20bs230')
        AND recipient_code IN ('20ss504', '20bs230')
        AND expires_at > NOW()
    )
    WITH CHECK (
        sender_code IN ('20ss504', '20bs230')
        AND recipient_code IN ('20ss504', '20bs230')
        AND sender_code <> recipient_code
    );

DROP POLICY IF EXISTS "shan_media_chunks_pair_access" ON public.shan_media_chunks;
CREATE POLICY "shan_media_chunks_pair_access"
    ON public.shan_media_chunks
    FOR ALL
    USING (expires_at > NOW())
    WITH CHECK (chunk_index >= 0);

DROP POLICY IF EXISTS "shan_call_signals_pair_access" ON public.shan_call_signals;
CREATE POLICY "shan_call_signals_pair_access"
    ON public.shan_call_signals
    FOR ALL
    USING (
        sender_code IN ('20ss504', '20bs230')
        AND recipient_code IN ('20ss504', '20bs230')
        AND expires_at > NOW()
    )
    WITH CHECK (
        sender_code IN ('20ss504', '20bs230')
        AND recipient_code IN ('20ss504', '20bs230')
        AND sender_code <> recipient_code
    );

-- Süresi dolmuş (24 saat) mesaj ve medya parçalarını temizleme fonksiyonu
CREATE OR REPLACE FUNCTION public.purge_expired_shan_data()
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
BEGIN
    DELETE FROM public.shan_media_chunks WHERE expires_at <= NOW();
    DELETE FROM public.shan_messages WHERE expires_at <= NOW();
    DELETE FROM public.shan_call_signals WHERE expires_at <= NOW();
END;
$$;

-- Yeni eklenen satırlarda otomatik süre temizliği tetikleyicisi
CREATE OR REPLACE FUNCTION public.trigger_purge_expired_shan()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
BEGIN
    DELETE FROM public.shan_messages WHERE expires_at <= NOW();
    DELETE FROM public.shan_call_signals WHERE expires_at <= NOW();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_purge_on_new_message ON public.shan_messages;
CREATE TRIGGER trg_purge_on_new_message
    AFTER INSERT ON public.shan_messages
    FOR EACH STATEMENT
    EXECUTE FUNCTION public.trigger_purge_expired_shan();

-- REST (anon/authenticated) izinleri ve PostgREST şema önbelleğini yenileme
GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE
    public.shan_users,
    public.shan_messages,
    public.shan_media_chunks,
    public.shan_call_signals
    TO anon, authenticated;

NOTIFY pgrst, 'reload schema';

