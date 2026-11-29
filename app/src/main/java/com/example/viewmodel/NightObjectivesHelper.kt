package com.example.viewmodel

import com.example.model.GameState
import com.example.model.NIGHT_CAMPAIGNS
import com.example.model.NightConfig
import com.example.model.ObjectiveStep
import com.example.model.Room

object NightObjectivesHelper {

    fun configFor(night: Int): NightConfig {
        return NIGHT_CAMPAIGNS.firstOrNull { it.nightNumber == night } ?: NIGHT_CAMPAIGNS.first()
    }

    fun getObjectives(state: GameState): List<ObjectiveStep> {
        return when (state.currentNight) {
            1 -> listOf(
                ObjectiveStep("Assaltar a Geladeira Principal (Cozinha)", state.fridgeRaided),
                ObjectiveStep("Sobreviver até às 06:00 AM", state.timeMinutes >= 360 || state.hasWon)
            )
            2 -> {
                val streetLabel = state.userRealStreetName ?: "Rua da Meia-Noite"
                listOf(
                    ObjectiveStep("Atravessar sua rua ($streetLabel) com guia do Enzo", state.playerRoom != Room.DARK_STREET),
                    ObjectiveStep("Assaltar Geladeira dos Amigos OU chegar ao Quarto", state.friendsFridgeRaided || (state.playerRoom == Room.BEDROOM && state.timeMinutes >= 20))
                )
            }
            3 -> listOf(
                ObjectiveStep("Ligar a Smart TV na Sala de Estar", state.tvDistracted),
                ObjectiveStep("Roubar +4 balas no Pote de Doces", state.candiesCollectedTotal >= 4)
            )
            4 -> listOf(
                ObjectiveStep("Hackear o Roteador Wi-Fi na Sala", state.routerHacked),
                ObjectiveStep("Aquecer lanche no Micro-ondas (Cozinha)", state.microwaveUsed)
            )
            5 -> listOf(
                ObjectiveStep("Religar o Disjuntor no Porão Escuro", state.breakerFixed),
                ObjectiveStep("Pegar pilhas na Gaveta dos Pais", state.drawerLooted)
            )
            6 -> listOf(
                ObjectiveStep("Expulsar Enzo Monstro da Inteligência (${state.enzoExpelledCount}/2)", state.enzoExpelledCount >= 2),
                ObjectiveStep("Assaltar a Geladeira Principal", state.fridgeRaided)
            )
            7 -> listOf(
                ObjectiveStep("Remover todos os 4 Cleibitos dos Pais", state.parentsBedCleibitosCount == 0),
                ObjectiveStep("Pegar Chaves na Garagem", state.carKeysCollected),
                ObjectiveStep("Acionar Alarme de Incêndio", state.isFireAlarmActive)
            )
            8 -> listOf(
                ObjectiveStep("Tomar Energético no Banheiro", state.energyDrinkUsed),
                ObjectiveStep("Pegar Caixa iFood na Rua Escura", state.ifoodCollected),
                ObjectiveStep("Retornar salvo ao Meu Quarto", state.ifoodCollected && state.playerRoom == Room.BEDROOM)
            )
            9 -> listOf(
                ObjectiveStep("Religar o Disjuntor no Porão", state.breakerFixed),
                ObjectiveStep("Hackear o Roteador Wi-Fi", state.routerHacked),
                ObjectiveStep("Assaltar a Geladeira Principal", state.fridgeRaided)
            )
            10 -> listOf(
                ObjectiveStep("Assaltar a Geladeira Principal", state.fridgeRaided),
                ObjectiveStep("Ir atrás da Geladeira (Segredo da Noite 11)", state.unlockedSecretNight11),
                ObjectiveStep("Jogar Console na Casa dos Amigos", state.arcadePlayed)
            )
            11 -> listOf(
                ObjectiveStep("Sobreviver ao Mundo Bugado (06:00 AM)", state.timeMinutes >= 420 || state.hasWon),
                ObjectiveStep("Alcançar a Saída Dimensional", state.playerRoom == Room.DARK_STREET)
            )
            else -> listOf(
                ObjectiveStep("Assaltar a Geladeira Principal", state.fridgeRaided),
                ObjectiveStep("Pegar Chaves na Garagem", state.carKeysCollected),
                ObjectiveStep("Jogar Console na Casa dos Amigos", state.arcadePlayed)
            )
        }
    }

    fun checkInstantObjectiveVictory(state: GameState): String? {
        return when (state.currentNight) {
            2 -> when {
                state.playerRoom == Room.FRIENDS_HOUSE && state.friendsFridgeRaided ->
                    "NOITE 2 CONCLUÍDA! Você atravessou a rua escura com o Enzo e assaltou a Geladeira dos Amigos!"
                state.playerRoom == Room.BEDROOM && state.timeMinutes >= 20 ->
                    "NOITE 2 CONCLUÍDA! Você voltou são e salvo para o seu quarto às 00:00!"
                else -> null
            }
            3 -> if (state.tvDistracted && state.candiesCollectedTotal >= 4)
                "NOITE 3 CONCLUÍDA! Smart TV ligou o desenho alto e você saqueou o Pote de Doces!" else null
            4 -> if (state.routerHacked && state.microwaveUsed)
                "NOITE 4 CONCLUÍDA! Roteador hackeado e lanche aquecido sem acordar a Mãe!" else null
            5 -> if (state.breakerFixed && state.drawerLooted)
                "NOITE 5 CONCLUÍDA! Você restaurou a energia do Porão no escuro e pegou pilhas extras!" else null
            6 -> if (state.enzoExpelledCount >= 2 && state.fridgeRaided)
                "NOITE 6 CONCLUÍDA! Você derrotou o caos do Enzo e devorou a geladeira!" else null
            7 -> if (state.parentsBedCleibitosCount == 0 && state.carKeysCollected && state.isFireAlarmActive)
                "NOITE 7 CONCLUÍDA! Cleibitos removidos, chaves da Garagem na mão e alarme tocando!" else null
            8 -> if (state.energyDrinkUsed && state.ifoodCollected && state.playerRoom == Room.BEDROOM)
                "NOITE 8 CONCLUÍDA! Entrega secreta do iFood resgatada na rua escura e levada pro quarto!" else null
            9 -> if (state.breakerFixed && state.routerHacked && state.fridgeRaided)
                "NOITE 9 CONCLUÍDA! Você furou o cerco total da família inteira!" else null
            10 -> if (state.fridgeRaided && state.carKeysCollected && state.arcadePlayed)
                "GRANDE FINAL CONCLUÍDO! Você completou as 10 Noites e desbloqueou a Noite Secreta 11!" else null
            11 -> if (state.timeMinutes >= 420 || state.playerRoom == Room.DARK_STREET)
                "NOITE 11 SECRETA CONCLUÍDA! Você conquistou o Acima da Realidade e venceu o pesadelo dimensional!" else null
            else -> null
        }
    }
}
