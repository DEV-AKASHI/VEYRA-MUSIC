-- ====================================================================
-- Orchard Account & Track Analysis Sync Schema
-- ====================================================================
-- This schema powers Orchard's cross-platform audio feature sync.
-- Deterministic audio analysis metadata (BPM, key, cue points, energy)
-- is stored by YouTube Video ID so all Orchard clients (Desktop & Mobile)
-- can share and retrieve analysis without redundant CPU/DSP processing.
-- ====================================================================

-- 1. Create track_analysis table
CREATE TABLE IF NOT EXISTS public.track_analysis (
    video_id TEXT PRIMARY KEY,
    duration DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    bpm DOUBLE PRECISION NOT NULL,
    musical_key TEXT DEFAULT '',
    key_confidence DOUBLE PRECISION DEFAULT 0.0,
    beat_confidence DOUBLE PRECISION DEFAULT 0.0,
    analysis_version INTEGER NOT NULL DEFAULT 12,
    analysis_data JSONB NOT NULL DEFAULT '{}'::jsonb,
    analyzed_by UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW())
);

-- CREATE TABLE IF NOT EXISTS does not update an existing deployment's default.
ALTER TABLE public.track_analysis ALTER COLUMN analysis_version SET DEFAULT 10;

-- 2. Indexes for fast lookup
CREATE INDEX IF NOT EXISTS idx_track_analysis_bpm ON public.track_analysis(bpm);
CREATE INDEX IF NOT EXISTS idx_track_analysis_key ON public.track_analysis(musical_key);
CREATE INDEX IF NOT EXISTS idx_track_analysis_version ON public.track_analysis(analysis_version);

-- 3. Automatic updated_at trigger
CREATE OR REPLACE FUNCTION public.handle_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = TIMEZONE('utc'::text, NOW());
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS set_track_analysis_updated_at ON public.track_analysis;
CREATE TRIGGER set_track_analysis_updated_at
    BEFORE UPDATE ON public.track_analysis
    FOR EACH ROW
    EXECUTE FUNCTION public.handle_updated_at();

-- 4. Enable Row Level Security (RLS)
ALTER TABLE public.track_analysis ENABLE ROW LEVEL SECURITY;

-- 5. RLS Policies
-- READ: Anyone (authenticated or anon) can read track analysis data
CREATE POLICY "Allow public read on track_analysis"
    ON public.track_analysis
    FOR SELECT
    USING (true);

-- INSERT: Authenticated users can insert/upload new track analysis
CREATE POLICY "Allow authenticated users to insert track_analysis"
    ON public.track_analysis
    FOR INSERT
    TO authenticated
    WITH CHECK (true);

-- UPDATE: Authenticated users can update existing track analysis (e.g. newer analysis version)
CREATE POLICY "Allow authenticated users to update track_analysis"
    ON public.track_analysis
    FOR UPDATE
    TO authenticated
    USING (true)
    WITH CHECK (true);

-- ====================================================================
-- 6. Service Keep-Alive Heartbeat (prevents Supabase free-tier pause)
-- ====================================================================
CREATE TABLE IF NOT EXISTS public.service_heartbeat (
    id INTEGER PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    last_ping_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW())
);

INSERT INTO public.service_heartbeat (id, last_ping_at)
VALUES (1, TIMEZONE('utc'::text, NOW()))
ON CONFLICT (id) DO NOTHING;

ALTER TABLE public.service_heartbeat ENABLE ROW LEVEL SECURITY;

CREATE OR REPLACE FUNCTION public.keep_alive()
RETURNS TIMESTAMPTZ
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    ping_time TIMESTAMPTZ := TIMEZONE('utc'::text, NOW());
BEGIN
    INSERT INTO public.service_heartbeat (id, last_ping_at)
    VALUES (1, ping_time)
    ON CONFLICT (id) DO UPDATE SET last_ping_at = EXCLUDED.last_ping_at;
    RETURN ping_time;
END;
$$;

REVOKE ALL ON FUNCTION public.keep_alive() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.keep_alive() TO anon, authenticated;

-- ====================================================================
-- 7. Personal Veyra Recap Listening Events (Private per-user sync)
-- ====================================================================
CREATE TABLE IF NOT EXISTS public.listening_events (
    id TEXT NOT NULL,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    video_id TEXT NOT NULL,
    title TEXT NOT NULL,
    artist TEXT NOT NULL DEFAULT '',
    album TEXT NOT NULL DEFAULT '',
    artwork_url TEXT NOT NULL DEFAULT '',
    duration_ms INTEGER NOT NULL DEFAULT 0,
    listened_ms INTEGER NOT NULL DEFAULT 0,
    bpm DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    musical_key TEXT NOT NULL DEFAULT '',
    genre TEXT NOT NULL DEFAULT '',
    source TEXT NOT NULL DEFAULT 'veyra',
    played_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW()),
    PRIMARY KEY (user_id, id)
);

CREATE INDEX IF NOT EXISTS idx_listening_events_user_played_at
    ON public.listening_events(user_id, played_at DESC);
CREATE INDEX IF NOT EXISTS idx_listening_events_user_video
    ON public.listening_events(user_id, video_id);

ALTER TABLE public.listening_events ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users read own listening_events" ON public.listening_events;
CREATE POLICY "Users read own listening_events"
    ON public.listening_events FOR SELECT
    TO authenticated
    USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users insert own listening_events" ON public.listening_events;
CREATE POLICY "Users insert own listening_events"
    ON public.listening_events FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users update own listening_events" ON public.listening_events;
CREATE POLICY "Users update own listening_events"
    ON public.listening_events FOR UPDATE
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users delete own listening_events" ON public.listening_events;
CREATE POLICY "Users delete own listening_events"
    ON public.listening_events FOR DELETE
    TO authenticated
    USING (auth.uid() = user_id);
