"""What a person has to do if a jar does not work with a new Minecraft."""

from modules import modules, new_range, new_version

GUIDE = "https://github.com/tuatmc/ServerUnneedGlobalIP/blob/main/docs/en/development.md#adding-a-module"


def advice(jar_name, minecraft):
    """Return the steps in Markdown."""
    module = next(module for module in modules() if module.jar_name == jar_name)
    return f"""\
Nothing was merged. If the new Minecraft is not the cause, re-run the failed jobs. Otherwise, a person does this on the \
branch `minecraft/{module.runtime}/{minecraft}` ([details]({GUIDE})):

1. `{module.directory}`: end `minecraftRange` after the versions that work, such as `[{module.name},{minecraft})`, and \
raise `c` of `version` with a new `changelog`
2. Add the module `{module.runtime}/{minecraft}` with `minecraftRange={new_range(module.runtime, minecraft)}` and \
`version={new_version(module)}`, and write the code that it needs"""
