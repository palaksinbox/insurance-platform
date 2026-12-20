-- Small demo data set for the hosted database (fits easily in a free 1 GB plan).
-- Run ONCE, after the app has started at least once (Flyway creates the tables).
-- Override sizes with -v policies=... -v claims=...

\if :{?policies} \else \set policies 5000 \endif
\if :{?claims}   \else \set claims 1500  \endif
\ir generate-data.sql
\ir score-seeded-claims.sql
