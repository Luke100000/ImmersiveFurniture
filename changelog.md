# 0.6.1

* Set UserAgent and tell the library what mod version was used for upload
* Fixed crashes and exploits from invalid furniture data
* Fixed the mallet ignoring protection mods
* Fixed other players not seeing sleeping poses
* Fixed furniture not dropping from explosions
* Fixed explosions leaving parts of large furniture behind
* Fixed structure blocks and templates only copying one block of large furniture
* Fixed a server crash with Sable
* Fixed furniture beds setting the spawn where beds don't work
* Fixed large furniture not being waterlogged
* Fixed recycling creating oversized stacks which got lost
* Fixed the config being reset on updates
* Fixed logging out of the library requiring a restart
* Fixed repeating textures drifting
* Fixed shift scrolling through elements only going one way
* Block outlines now use loader events for better mod compatibility
* Fixed the third person camera zooming into sleeping players
* Fixed blocks being placed when clicking parts of large furniture
* Atlas chat links now use client commands for better mod compatibility
* Fixed furniture beds working during the day and in the Nether on 26.3
* Fixed opaque block outlines on 26.3

# 0.6.0

* Seats and beds now cost a bit more
* Better handling of 404 furniture
* Fixed 32px and 128px texture pack getting rejected
* Fixed beds not working as respawn points
* Mods exporting furniture as block now tend to work more reliably
* Fixed emissive faces on block edges not glowing
* Elements can now be rotated around all three axes
* The editor shows the axis an element is rotated around or dragged along
* The editor preview is now rendered in perspective
* Fixed furniture identifiers leaking between worlds
* Fixed ambient occlusion artifacts on rotated elements
* Added camera panning in the editor
* Preserved baked textures in the editor for elements with missing or unavailable materials
* Fixed crash on some furniture with many item sprites

# 0.5.0

* Added the mallet to quickly move furniture one pixel around
* Fixed culling issues
* Fixed a crash maybe
* Lazy asset loading for faster bootup
* Furniture are now considered solid

# 0.4.1

* Fixed crashes

# 0.4.0

* Added similar furniture search
* Added hot and popular sorting
* Added custom tags and requires you to name and tag content to improve search
* Added like counts and upload dates to the library
* Fixed preview flickering
* Fixed overlapping buttons on small window sizes
* Fixed a crash with some modded blocks (#73)
* Fixed a possible server freeze near unloaded chunks (#75)
* Improved preview size and added a reference grid
* Added flip XYZ button
* Added opening library links by pasting them into the library

# 0.3.4

* Fixed crashes on a corrupted cache
* Fixed failed library downloads not retrying
* Fixed concurrent random access errors
* Fixed a crash with Dynamic Trees
* Fixed sleeping in furniture beds on Sable sublevels
* Added configurable entity and scratch atlas sizes
* Fixed atlas size limits to respect configuration and graphics hardware
* Fixed autosaves losing baked textures

# 0.3.3

* Fixed particle emitter not respecting block rotation

# 0.3.2

* Fixed crashing crashes caused by crashing Sable support

# 0.3.1

* Overall performance improvements for furniture items, editor, and furniture entities
* Added `bakedAtlasSize` config
* Added atlas refresh notification for long game sessions
* Fixed gigalags when having too many furniture around
* Fixed items in inventory being quite slow
* Fixed furniture being a bit dark in the GUI on 1.21.1
* Fixed artisans table not having any durability

# 0.3.0

* GUI is now larger by default
* Fixed a crash on some rotated animated textures
* Sounds now stop when playing the next preview or destroying the block

# 0.2.2

* Disabled culling

# 0.2.1

* Fixed login not working

# 0.2.0

> Backup world, there is a small chance that some placed furniture is removed

* Reduced memory usage when FerriteCore is not installed
* Added pixel-perfect placement mode (Thanks GlobalHive!)
* Added recipe to duplicate furniture with material
* Fixed recycling recipe accepting any item
* Added `requiredCraftingPermissionLevel` to config
* Replaced vanilla’s ultra-slow outline renderer with a fast one
* Particle/Sound Emitter now triggers hand animations
* Added open URL popup instead of opening links directly
* Furniture now has a powered flag, fixing some weird redstone interactions between them
* Fixed local library blocked by network delays
* Added compat with Sodium Extras
* Fixed bed alignment on Forge
* Fixed some rare crashes and incompatibilities

# 0.1.3

* Fixed worker thread preventing server shutdown
* Added furniture recycling (shapeless crafting recipe)
* Fixed hand animations when interacting with furniture
* Fixed items on shelves only rendering when no empty slots inbetween

# 0.1.2

* Dragging multiple elements now moves in sync
* Fixed deadlocks
* Fixed a few lags-pikes when loading chunks
* Fixed vanilla blocks being tagged as modded
* Axes now destroy furniture faster
* Improved search

# 0.1.1

* Fixed interactions blocked
* Fixed sync issues on forge
* Fixed texture issues when changing graphics settings mid-game
* Fixed stretched textures when maxMipLevel > 0

# 0.1.0

* Added furniture states
    * Elements can now be enabled/disabled based on furniture active state
    * This allows, for example, doors, traps, yapping animations, etc.
* Added "Item Sprites" to display an item in the inventory rather than a sprite
* Some special sounds are no longer played globally
* Fixed out-of-sync model previews in the editor

# 0.0.9

* Fixed a crash

# 0.0.8

* Furniture now has an active state
    * Reacts to redstone signals
    * Can be toggled with right-click (if enabled in the editor)
    * Can be toggled to also affect light
* Comparator now reads inventory fill state
* Optimized and threaded shape generation to avoid spikes at super complex models
    * Only the selected block of multi-block furniture is now outlined when hovered
* Beds now allow respawning
* Fixed position when sleeping
* Dismount position on sitting furniture is now way more reasonable
* New worlds can now be copied without data loss
* Destroying furniture now kicks off passengers
* You can now hold ctrl to keep the screen open when crafting furniture
* Crafting sounds
* Added better furniture sorting to balance popular and new furniture

# 0.0.7

* Fixed interact not interacting on Forge
* Fixed issues with mipmapping

# 0.0.6

* Added multi-selection
* Fixed poses not being rotatable and the front is marked
* Added ctrl-A (select all) and ctrl-D (duplicate) shortcut
* Fixed sounds playing twice
* Fix cache degradation

# 0.0.5

* Fixed crashes and bugs
* Fixed tiled rotated sprites
* Users can now upload modified furniture
* Missing sprites are no longer rendered (instead of ugly missing textures)
* Fixed used resources and mods not tracked in the tooltip

# 0.0.4

* Fixes and improvements
* Interact sounds and particles are now shared in multiplayer

# 0.0.3

* Added autosave
* Added emission to materials and sprites
* Improved transparent rendering
* Improved ambient occlusion on transparent elements
* Transparent elements no longer cull other elements
* Fixed Artisans table is not dropping itself
* Added some anti-z-fighting (Does not replace proper modeling!)
* Sprites now support tile mode (mostly interesting for liquids and co)
* Fixed Sodium incompatibility pausing animations

# 0.0.2

* Fixed a crash

# 0.0.1

Initial release