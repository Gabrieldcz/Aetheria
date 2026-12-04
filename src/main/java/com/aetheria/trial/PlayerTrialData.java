package com.aetheria.trial;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Estado da provacao do jogador.
 *
 * <p>Guarda os UUIDs dos mobs da onda atual. Contar "mobs vivos por UUID" e mais robusto
 * que contar por evento de morte: funciona mesmo se o mob morrer de fogo, de queda ou
 * levar /kill, e nao depende de quem deu o ultimo golpe.</p>
 */
public record PlayerTrialData(
        String activeTrial,
        int waveIndex,
        List<String> mobs,
        List<String> completed) {

    public static final String NONE = "";

    private static final Codec<List<String>> STRING_LIST = Codec.STRING.listOf();

    public static final Codec<PlayerTrialData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("active_trial", NONE).forGetter(PlayerTrialData::activeTrial),
            Codec.INT.optionalFieldOf("wave_index", 0).forGetter(PlayerTrialData::waveIndex),
            STRING_LIST.optionalFieldOf("mobs", List.<String>of()).forGetter(PlayerTrialData::mobs),
            STRING_LIST.optionalFieldOf("completed", List.<String>of()).forGetter(PlayerTrialData::completed)
    ).apply(instance, PlayerTrialData::new));

    public PlayerTrialData {
        mobs = List.copyOf(mobs);
        completed = List.copyOf(completed);
    }

    public static PlayerTrialData empty() {
        return new PlayerTrialData(NONE, 0, List.of(), List.of());
    }

    public boolean isRunning() {
        return !NONE.equals(this.activeTrial);
    }

    public boolean isCompleted(String trialId) {
        return this.completed.contains(trialId);
    }

    public PlayerTrialData withStart(String trialId) {
        return new PlayerTrialData(trialId, 0, List.of(), this.completed);
    }

    public PlayerTrialData withMobs(List<String> mobs) {
        return new PlayerTrialData(this.activeTrial, this.waveIndex, mobs, this.completed);
    }

    public PlayerTrialData withWave(int waveIndex) {
        return new PlayerTrialData(this.activeTrial, waveIndex, List.of(), this.completed);
    }

    /** Encerra a provacao; se concluida, registra no historico. */
    public PlayerTrialData finish(boolean success) {
        List<String> done = this.completed;
        if (success && !done.contains(this.activeTrial)) {
            done = new ArrayList<>(done);
            done.add(this.activeTrial);
        }
        return new PlayerTrialData(NONE, 0, List.of(), done);
    }
}
