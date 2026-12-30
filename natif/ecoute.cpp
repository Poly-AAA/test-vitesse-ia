// Écoute qui reste chargée : on lui donne un fichier WAV par ligne, elle rend le texte sur une ligne.
#include "transcribe.h"
#include "wav.h"
#include <cstdio>
#include <cstdlib>
#include <iostream>
#include <string>
#include <vector>
static void ligne(const char * k, std::string t) {
    for (char & c : t) if (c == '\n' || c == '\r') c = ' ';
    std::printf("%s %s\n", k, t.c_str()); std::fflush(stdout);
}
int main(int n, char ** a) {
    if (n < 2) return 2;
    transcribe_model_load_params mp; transcribe_model_load_params_init(&mp); mp.backend = TRANSCRIBE_BACKEND_CPU;
    transcribe_session_params sp; transcribe_session_params_init(&sp); sp.n_threads = n > 2 ? std::atoi(a[2]) : 4;
    transcribe_run_params rp; transcribe_run_params_init(&rp); rp.language = "fr"; rp.timestamps = TRANSCRIBE_TIMESTAMPS_NONE;
    transcribe_session * s = nullptr;
    transcribe_status st = transcribe_open(a[1], &mp, &sp, &s);
    if (st != TRANSCRIBE_OK) { ligne("MORT", transcribe_status_string(st)); return 1; }
    std::vector<float> chauffe(16000, 0.0f); transcribe_run(s, chauffe.data(), (int) chauffe.size(), &rp);
    ligne("PRET", "");
    std::string f;
    while (std::getline(std::cin, f)) {
        std::vector<float> pcm; std::string e;
        if (!transcribe_cli::load_wav_mono_16k(f, pcm, e)) { ligne("ERREUR", e); continue; }
        st = transcribe_run(s, pcm.data(), (int) pcm.size(), &rp);
        if (st != TRANSCRIBE_OK) { ligne("ERREUR", transcribe_status_string(st)); continue; }
        const char * t = transcribe_full_text(s); ligne("TEXTE", t ? t : "");
    }
    transcribe_close(s); return 0;
}
