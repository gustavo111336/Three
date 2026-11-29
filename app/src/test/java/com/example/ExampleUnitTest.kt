package com.example

import com.example.engine.WorldMap3D
import com.example.model.ANALOG_LORE_TAPES
import com.example.model.FRIDGE_MENU
import com.example.model.GameState
import com.example.model.NIGHT_CAMPAIGNS
import com.example.model.PropType
import com.example.model.Room
import com.example.model.SHOP_ITEMS
import com.example.viewmodel.NightObjectivesHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun worldMap3D_all12RoomsAndDoorsWorkCorrectly() {
        assertEquals(Room.BEDROOM, WorldMap3D.getRoomAt(3.8f, 8.4f))
        assertEquals(Room.HALLWAY, WorldMap3D.getRoomAt(10.5f, 8.4f))
        assertEquals(Room.BATHROOM, WorldMap3D.getRoomAt(3.8f, 2.5f))
        assertEquals(Room.SISTER_ROOM, WorldMap3D.getRoomAt(10.5f, 2.5f))
        assertEquals(Room.KITCHEN, WorldMap3D.getRoomAt(18.8f, 8.0f))
        assertEquals(Room.BASEMENT, WorldMap3D.getRoomAt(3.8f, 13.2f))
        assertEquals(Room.LIVING_ROOM, WorldMap3D.getRoomAt(10.5f, 13.2f))
        assertEquals(Room.PARENTS_ROOM, WorldMap3D.getRoomAt(18.8f, 13.2f))
        assertEquals(Room.GARAGE, WorldMap3D.getRoomAt(18.8f, 17.5f))
        assertEquals(Room.DARK_STREET, WorldMap3D.getRoomAt(10.5f, 21.2f))
        assertEquals(Room.BACKYARD, WorldMap3D.getRoomAt(24.5f, 10.5f))
        assertEquals(Room.FRIENDS_HOUSE, WorldMap3D.getRoomAt(21.5f, 2.5f))

        // Bedroom door tile (6,8) should block when closed and allow passage when open
        assertEquals(0, WorldMap3D.getTile(6, 8, isDoorClosed = false))
        assertEquals(9, WorldMap3D.getTile(6, 8, isDoorClosed = true))
        assertTrue(WorldMap3D.isWalkable(3.8f, 8.4f, isDoorClosed = true))
        assertFalse(WorldMap3D.isWalkable(6.5f, 8.5f, isDoorClosed = true))
    }

    @Test
    fun worldMap3D_pathfindingAndPropsAreValid() {
        val step = WorldMap3D.nextStepToward(18.8f, 13.2f, 3.8f, 8.4f, isDoorClosed = false)
        assertNotNull(step)
        assertEquals(33, WorldMap3D.worldProps.size)
        val propTypes = WorldMap3D.worldProps.map { it.type }.toSet()
        assertTrue(PropType.HAUNTED_MIRROR in propTypes)
        assertTrue(PropType.LANDLINE_PHONE in propTypes)
        assertTrue(PropType.TAPE_RECORDER in propTypes)
        assertTrue(PropType.MEDICINE_CABINET in propTypes)
        assertTrue(PropType.KITCHEN_SINK in propTypes)
        assertTrue(PropType.OLD_RADIO in propTypes)
        assertTrue(PropType.CURSED_PAINTING in propTypes)
        assertTrue(PropType.STREET_SIGN in propTypes)
        assertTrue(PropType.STREET_LAMP in propTypes)
        assertTrue(PropType.BAKERY_CORNER in propTypes)
        assertTrue(PropType.BUS_STOP in propTypes)
        assertTrue(PropType.CORNER_STORE in propTypes)
        assertTrue(FRIDGE_MENU.size >= 8)
        assertEquals(6, SHOP_ITEMS.size)
        assertEquals(5, ANALOG_LORE_TAPES.size)
    }

    @Test
    fun psychologicalHorrorDefaults_areValid() {
        val state = GameState()
        assertEquals(100f, state.sanity, 0.01f)
        assertEquals(18f, state.thirst, 0.01f)
        assertEquals(0, state.distractCooldown)
        assertEquals(0f, state.enzoFreezeProgress, 0.01f)
        assertFalse(state.isNightVisionActive)
        assertFalse(state.showPsychVideoFlash)
        assertFalse(state.phoneRinging)
        assertTrue(state.discoveredLoreTapes.isEmpty())
    }

    @Test
    fun tenNightsCampaign_andObjectivesEvaluationWork() {
        assertEquals(11, NIGHT_CAMPAIGNS.size)
        assertEquals((1..11).toList(), NIGHT_CAMPAIGNS.map { it.nightNumber })

        val night5Incomplete = GameState(currentNight = 5, breakerFixed = true, drawerLooted = false)
        assertNull(NightObjectivesHelper.checkInstantObjectiveVictory(night5Incomplete))
        assertEquals(2, NightObjectivesHelper.getObjectives(night5Incomplete).size)

        val night5Done = night5Incomplete.copy(drawerLooted = true)
        assertNotNull(NightObjectivesHelper.checkInstantObjectiveVictory(night5Done))

        val night10Done = GameState(
            currentNight = 10,
            fridgeRaided = true,
            carKeysCollected = true,
            arcadePlayed = true
        )
        assertNotNull(NightObjectivesHelper.checkInstantObjectiveVictory(night10Done))
    }
}
