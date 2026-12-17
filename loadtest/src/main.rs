//! Real-protocol clients for load tests. Unlike the plugin's NMS bots, these make the server read
//! movement packets, track them for every viewer and encode, compress and send everything a person
//! would get. They join with nothing but a connection: the server matchmakes them into parties of
//! `party.max-players` and requeues them after each match, as it does for people.
//!
//! In the lobby and on the board they mostly stand and look around, with short walks, a swing every
//! few seconds (that settles a rolling die) and a click on Ready in the prep phase. While a
//! minigame sidebar is shown they sprint around, chase and hit the nearest player, jump and
//! right-click now and then.
//!
//! The server needs `online-mode=false` and `party.max-instances` above `count / max-players` plus
//! the rooms still waiting.
//!
//! ```text
//! cargo run --release -- --server localhost:25566 --count 64
//! ```
//!
//! azalea cannot parse some of McParty's text components (sidebar scores, entity names). It drops
//! those packets on the client only, and its log of them is silenced: the server built, encoded
//! and sent them all the same.

use std::time::{Duration, Instant};

use azalea::{
    InGameState, SprintDirection, StartSprintEvent, StartWalkEvent, WalkDirection,
    app::{App, Plugin, Update},
    bot::direction_looking_at,
    buf::AzBufVar,
    connection::RawConnection,
    core::{entity_id::MinecraftEntityId, tick::GameTick},
    disconnect::DisconnectEvent,
    ecs::prelude::*,
    entity::{
        Jumping, LocalEntity, LookDirection, Physics, Position, dimensions::EntityDimensions,
        inventory::Inventory, metadata::Player,
    },
    interact::StartUseItemEvent,
    inventory::SetSelectedHotbarSlotEvent,
    nearest_entity::EntityFinder,
    packet::game::{ReceiveGamePacketEvent, SendGamePacketEvent},
    prelude::*,
    protocol::packets::game::{
        ClientboundGamePacket, c_set_display_objective::DisplaySlot, c_set_objective::Method,
        s_interact::InteractionHand, s_swing::ServerboundSwing,
    },
    registry::builtin::ItemKind,
    swarm::prelude::*,
};
use clap::Parser;
use tracing_subscriber::{
    filter::{LevelFilter, Targets},
    prelude::*,
};

/// Sidebar objective of `MatchHud`; the lobby and board sidebar is `mcparty_hud`.
const MATCH_OBJECTIVE: &str = "mcparty";
/// Hotbar slot of the prep phase Ready item (`PrepItems.READY`, a lime dye until clicked).
const READY_SLOT: u8 = 0;
/// Play-state id of `ServerboundAttackPacket` in 26.1.x.
const ATTACK_PACKET_ID: u8 = 0x01;
const HUNT_RANGE: f64 = 24.0;
const REACH: f64 = 3.0;
/// Degrees the head turns per tick at most, so turns span several rotation packets.
const TURN_STEP: f32 = 25.0;
const REPORT_TICKS: u32 = 200;

#[derive(Parser)]
#[command(about = "Real-protocol clients that join McParty like players")]
struct Args {
    /// Server address
    #[arg(short, long, default_value = "localhost:25566")]
    server: String,
    /// Number of clients
    #[arg(short, long, default_value_t = 8)]
    count: usize,
    /// Name prefix, followed by the client number
    #[arg(long, default_value = "lt")]
    prefix: String,
    /// Milliseconds between two joins (each waits for the previous one to be in game)
    #[arg(long, default_value_t = 250)]
    join_ms: u64,
}

#[tokio::main]
async fn main() -> AppExit {
    let args = Args::parse();
    let filter = Targets::new()
        .with_default(LevelFilter::WARN)
        .with_target("azalea_client::plugins::connection", LevelFilter::OFF)
        .with_target("azalea_client::plugins::interact", LevelFilter::ERROR)
        .with_target("azalea_entity::plugin::indexing", LevelFilter::ERROR);
    tracing_subscriber::registry()
        .with(tracing_subscriber::fmt::layer())
        .with(filter)
        .init();

    let mut builder = SwarmBuilder::new()
        .add_plugins(PlayerLikePlugin)
        .join_delay(Duration::from_millis(args.join_ms));
    for i in 0..args.count {
        builder = builder.add_account(Account::offline(&format!("{}{i:03}", args.prefix)));
    }
    builder.start(args.server.as_str()).await
}

struct PlayerLikePlugin;

impl Plugin for PlayerLikePlugin {
    fn build(&self, app: &mut App) {
        app.insert_resource(Totals { started: Instant::now(), disconnects: 0 })
            .add_systems(Update, (track_sidebar, count_disconnects).chain())
            .add_systems(GameTick, (give_brains, act, report).chain());
    }
}

#[derive(Resource)]
struct Totals {
    started: Instant,
    disconnects: u32,
}

#[derive(Clone, Copy, PartialEq)]
enum Plan {
    Stand,
    Walk,
    Sprint,
    Hunt(Entity),
}

#[derive(Component)]
struct Brain {
    rng: fastrand::Rng,
    in_match: bool,
    plan: Plan,
    plan_ticks: u32,
    yaw: f32,
    pitch: f32,
    swing_in: u32,
    use_in: u32,
    attack_in: u32,
    ready_in: Option<u32>,
}

impl Brain {
    fn new(seed: u64) -> Self {
        let mut rng = fastrand::Rng::with_seed(seed);
        Self {
            swing_in: rng.u32(40..120),
            use_in: rng.u32(40..160),
            rng,
            in_match: false,
            plan: Plan::Stand,
            plan_ticks: 0,
            yaw: 0.0,
            pitch: 0.0,
            attack_in: 0,
            ready_in: None,
        }
    }

    /// Picks the next plan and how many ticks it lasts.
    fn next_plan(&mut self, nearest: Option<Entity>) -> (Plan, u32) {
        let roll = self.rng.f32();
        if !self.in_match {
            return if roll < 0.25 {
                (Plan::Walk, self.rng.u32(10..30))
            } else {
                (Plan::Stand, self.rng.u32(20..80))
            };
        }
        match nearest {
            Some(target) if roll < 0.5 => (Plan::Hunt(target), self.rng.u32(20..60)),
            _ if roll < 0.9 => (Plan::Sprint, self.rng.u32(20..60)),
            _ => (Plan::Stand, self.rng.u32(10..30)),
        }
    }
}

fn give_brains(
    new: Query<Entity, (With<LocalEntity>, Without<Brain>)>,
    mut commands: Commands,
    mut seed: Local<u64>,
) {
    for entity in &new {
        *seed += 1;
        commands
            .entity(entity)
            .insert(Brain::new(entity.to_bits() ^ seed.wrapping_mul(0x9E37_79B9_7F4A_7C15)));
    }
}

/// Follows the sidebar objective: `MatchHud` shows its own while a minigame runs.
fn track_sidebar(mut packets: MessageReader<ReceiveGamePacketEvent>, mut brains: Query<&mut Brain>) {
    for event in packets.read() {
        let in_match = match event.packet.as_ref() {
            ClientboundGamePacket::SetDisplayObjective(p) if p.slot == DisplaySlot::Sidebar => {
                p.objective_name == MATCH_OBJECTIVE
            }
            ClientboundGamePacket::SetObjective(p)
                if p.method == Method::Remove && p.objective_name == MATCH_OBJECTIVE =>
            {
                false
            }
            _ => continue,
        };
        if let Ok(mut brain) = brains.get_mut(event.entity) {
            brain.in_match = in_match;
        }
    }
}

fn count_disconnects(
    mut events: MessageReader<DisconnectEvent>,
    mut brains: Query<&mut Brain>,
    mut totals: ResMut<Totals>,
) {
    for event in events.read() {
        totals.disconnects += 1;
        if let Ok(mut brain) = brains.get_mut(event.entity) {
            brain.in_match = false;
        }
        if let Some(reason) = &event.reason {
            println!("disconnect: {}", reason.to_ansi());
        }
    }
}

#[allow(clippy::too_many_arguments, clippy::type_complexity)]
fn act(
    mut bots: Query<
        (
            Entity,
            &mut Brain,
            &Position,
            &EntityDimensions,
            &mut LookDirection,
            &mut Jumping,
            &Physics,
            &Inventory,
            &MinecraftEntityId,
            &mut RawConnection,
        ),
        With<LocalEntity>,
    >,
    players: EntityFinder<With<Player>>,
    others: Query<(&Position, &MinecraftEntityId)>,
    mut walks: MessageWriter<StartWalkEvent>,
    mut sprints: MessageWriter<StartSprintEvent>,
    mut uses: MessageWriter<StartUseItemEvent>,
    mut commands: Commands,
) {
    for (entity, mut brain, position, dimensions, mut look, mut jumping, physics, inventory, own_id, mut connection) in
        &mut bots
    {
        let brain = &mut *brain;
        brain.attack_in = brain.attack_in.saturating_sub(1);

        if brain.plan_ticks == 0 {
            // Bots in one world share entities, so another bot's view of this one is not itself
            let nearest = brain
                .in_match
                .then(|| {
                    players
                        .nearby_entities_to_entity(entity, HUNT_RANGE)
                        .filter(|(other, _)| others.get(*other).is_ok_and(|(_, id)| id != own_id))
                        .min_by(|a, b| a.1.total_cmp(&b.1))
                        .map(|(other, _)| other)
                })
                .flatten();
            let (plan, ticks) = brain.next_plan(nearest);
            if !matches!(plan, Plan::Hunt(_)) {
                brain.yaw = look.y_rot() + brain.rng.f32() * 240.0 - 120.0;
                brain.pitch = brain.rng.f32() * 50.0 - 20.0;
            }
            match plan {
                Plan::Stand => {
                    walks.write(StartWalkEvent { entity, direction: WalkDirection::None });
                }
                Plan::Walk => {
                    walks.write(StartWalkEvent { entity, direction: WalkDirection::Forward });
                }
                Plan::Sprint | Plan::Hunt(_) => {
                    sprints.write(StartSprintEvent { entity, direction: SprintDirection::Forward });
                }
            }
            brain.plan = plan;
            brain.plan_ticks = ticks;
        }
        brain.plan_ticks -= 1;

        if let Plan::Hunt(target) = brain.plan {
            match others.get(target) {
                Ok((target_position, target_id)) => {
                    let eye = position.up(dimensions.eye_height.into());
                    let goal = direction_looking_at(eye, target_position.up(1.5));
                    brain.yaw = goal.y_rot();
                    brain.pitch = goal.x_rot();
                    if brain.attack_in == 0 && position.distance_to(**target_position) < REACH {
                        attack(&mut connection, *target_id);
                        commands.trigger(SendGamePacketEvent::new(
                            entity,
                            ServerboundSwing { hand: InteractionHand::MainHand },
                        ));
                        brain.attack_in = brain.rng.u32(10..14);
                    }
                }
                Err(_) => brain.plan_ticks = 0,
            }
        }

        let yaw_step = wrap_degrees(brain.yaw - look.y_rot()).clamp(-TURN_STEP, TURN_STEP);
        let pitch_step = (brain.pitch - look.x_rot()).clamp(-TURN_STEP, TURN_STEP);
        if yaw_step.abs() > 0.1 || pitch_step.abs() > 0.1 {
            let turned = LookDirection::new(look.y_rot() + yaw_step, look.x_rot() + pitch_step);
            look.update(turned);
        }

        **jumping = brain.plan != Plan::Stand
            && (physics.horizontal_collision || (brain.in_match && brain.rng.f32() < 0.03));

        brain.swing_in -= 1;
        if brain.swing_in == 0 {
            commands.trigger(SendGamePacketEvent::new(
                entity,
                ServerboundSwing { hand: InteractionHand::MainHand },
            ));
            brain.swing_in = if brain.in_match { brain.rng.u32(30..100) } else { brain.rng.u32(40..120) };
        }

        if brain.in_match {
            brain.ready_in = None;
            brain.use_in -= 1;
            if brain.use_in == 0 {
                uses.write(StartUseItemEvent { entity, hand: InteractionHand::MainHand, force_block: None });
                brain.use_in = brain.rng.u32(40..160);
            }
            continue;
        }

        let menu = &inventory.inventory_menu;
        let ready_shown = menu
            .slot(menu.hotbar_slots_range().start() + READY_SLOT as usize)
            .is_some_and(|item| item.kind() == ItemKind::LimeDye);
        brain.ready_in = match (ready_shown, brain.ready_in) {
            (false, _) => None,
            (true, None) => Some(brain.rng.u32(20..60)),
            (true, Some(0)) if inventory.selected_hotbar_slot != READY_SLOT => {
                commands.trigger(SetSelectedHotbarSlotEvent { entity, slot: READY_SLOT });
                Some(2)
            }
            (true, Some(0)) => {
                uses.write(StartUseItemEvent { entity, hand: InteractionHand::MainHand, force_block: None });
                // Still a lime dye two seconds later means the click was lost
                Some(40)
            }
            (true, Some(ticks)) => Some(ticks - 1),
        };
    }
}

/// Sends `ServerboundAttackPacket` by hand: azalea 0.16 writes its target as a fixed i32 instead
/// of a VarInt and Paper kicks for it (azalea #377, fixed after 0.16).
fn attack(connection: &mut RawConnection, target: MinecraftEntityId) {
    let Some(network) = connection.net_conn() else {
        return;
    };
    let mut packet = vec![ATTACK_PACKET_ID];
    target
        .azalea_write_var(&mut packet)
        .expect("writing to a Vec cannot fail");
    if let Err(error) = network.write_raw(&packet) {
        println!("attack not sent: {error}");
    }
}

fn wrap_degrees(degrees: f32) -> f32 {
    (degrees + 180.0).rem_euclid(360.0) - 180.0
}

fn report(
    brains: Query<&Brain, With<InGameState>>,
    totals: Res<Totals>,
    mut ticks: Local<u32>,
) {
    *ticks += 1;
    if !ticks.is_multiple_of(REPORT_TICKS) {
        return;
    }
    let online = brains.iter().count();
    let in_match = brains.iter().filter(|brain| brain.in_match).count();
    println!(
        "{:>5}s  online {online:>4}  minigame {in_match:>4}  lobby/board {:>4}  disconnects {}",
        totals.started.elapsed().as_secs(),
        online - in_match,
        totals.disconnects
    );
}
