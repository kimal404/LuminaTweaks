# Notice & Legal Attribution

LuminaTweaks
Copyright (c) 2026 kimal404

This product includes software developed by kimal404 and is licensed under the Apache License, Version 2.0.

--------------------------------------------------------------------------------

### Third-Party Acknowledgements & References

This project incorporates adapted components, architectural patterns, and design inspirations from the following open-source developers and projects:

* **Encore Tweaks**
  Copyright (C) 2024-2026 Rem01Gaming
  Source: https://github.com/Rem01Gaming/encore
  Contribution: Referenced for system performance tweak logic and adapted for `IProcessObserver` / ActivityManager binder process monitoring in `daemon/src/binder/`; original copyright headers are preserved in those files. Licensed under the Apache License, Version 2.0.

* **Binder Resolver**
  Copyright (C) 2026 Rem01Gaming
  Source: https://github.com/Rem01Gaming/binder_resolver
  Contribution: Runtime binder transaction-code resolver. The prebuilt `binder_resolver.apk` is redistributed unmodified under the Apache License, Version 2.0.

* **AndroidHiddenApiBypass**
  Copyright (C) 2021-2025 LSPosed
  Source: https://github.com/LSPosed/AndroidHiddenApiBypass
  Contribution: Bundled inside `binder_resolver.apk` for hidden API access. Licensed under the Apache License, Version 2.0.

* **kala-ebpf**
  Copyright (C) 2026 Pavelc4
  Source: https://github.com/pavelc4/kala
  Contribution: Per-PID eBPF uprobe on `Surface::queueBuffer` used by the FPS sampler, including the prebuilt BPF object. Licensed under the MIT License.

* **AZenith**
  Copyright (C) 2025-2026 Zexshia
  Source: https://github.com/Liliya2727/AZenith
  Contribution: ColorEngine theme system transplanted into `manager/app/src/main/java/com/luminatweaks/ui/theme/` (dynamic color generation, accent intensity, and color personalization), as well as UI/UX and feature design references across Game Deck overlay workflows, widget customization, and display refresh rate handling. Licensed under the Apache License, Version 2.0.

--------------------------------------------------------------------------------

### Disclaimer

This software is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.

USE AT YOUR OWN RISK (DWYOR). The author (@kimal404) assumes no responsibility or liability for any bricked devices, damaged partitions, hardware degradation, or data loss resulting from the installation or usage of this module.

## Theme & Color System Components (Apache License 2.0)

Portions of the Material 3 theme engine, color scheme animation, and accent saturation logic are adapted from open-source components licensed under the Apache License, Version 2.0:

- Copyright (C) 2025-2026 Zexshia
- Copyright (C) 2026-2027 KowX

Licensed under the Apache License, Version 2.0 (the "License");
you may not use these files except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0
