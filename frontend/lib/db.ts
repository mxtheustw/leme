import postgres from "postgres";

declare global {
  // eslint-disable-next-line no-var
  var __leme_sql: ReturnType<typeof postgres> | undefined;
}

function create() {
  const url = process.env.DATABASE_URL;
  if (!url) throw new Error("DATABASE_URL não configurada");
  return postgres(url, {
    ssl: "require",
    max: 3,
    idle_timeout: 20,
    // NUMERIC vem como string por padrão; aqui vira number
    types: {
      numeric: {
        to: 1700,
        from: [1700],
        serialize: (x: number) => String(x),
        parse: (x: string) => Number(x),
      },
      // DATE fica como texto "YYYY-MM-DD" (evita confusão de fuso horário)
      date: {
        to: 1082,
        from: [1082],
        serialize: (x: string) => x,
        parse: (x: string) => x,
      },
    },
  });
}

export const sql = globalThis.__leme_sql ?? create();
if (process.env.NODE_ENV !== "production") globalThis.__leme_sql = sql;
