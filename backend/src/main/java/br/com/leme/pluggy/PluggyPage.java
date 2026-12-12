package br.com.leme.pluggy;

import java.util.List;

/** Formato das listas da Pluggy. "next" só existe nos endpoints com cursor. */
record PluggyPage<T>(List<T> results, String next) {
}
