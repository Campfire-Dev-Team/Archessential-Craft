---
license: other
license_name: bespoke-lora-trained-license
license_link: https://multimodal.art/civitai-licenses?allowNoCredit=False&allowCommercialUse=Image&allowDerivatives=True&allowDifferentLicense=True
tags:
- text-to-image
- stable-diffusion
- lora
- diffusers
- template:sd-lora
- pixel art
- minecraft
- pixel
- style
- textures

base_model: runwayml/stable-diffusion-v1-5
instance_prompt: 
widget:
- text: ' '
  output:
    url: >-
      1391548.jpeg
- text: ' '
  output:
    url: >-
      1391559.jpeg

---

# Plixel - Minecraft 

<Gallery />





## Model description

<p>This model is made to generate minecraft images using Stable Diffusion 1.5<img src="https://image.civitai.com/xG1nkqKTMzGDvpLrqFT7WA/8a57190d-eadd-4c32-b8f9-abbc844e4e57/width=525/8a57190d-eadd-4c32-b8f9-abbc844e4e57.jpeg" /></p><p><a target="_blank" rel="ugc" href="https://www.reddit.com/r/feedthebeast/comments/14osn10/ai_generated_textures_tests/">Reddit Post 1</a></p>



## Download model

Weights for this model are available in Safetensors format.

[Download](/OVAWARE/plixel-minecraft/tree/main) them in the Files & versions tab.

## Use it with the [🧨 diffusers library](https://github.com/huggingface/diffusers)

```py
from diffusers import AutoPipelineForText2Image
import torch

pipeline = AutoPipelineForText2Image.from_pretrained('runwayml/stable-diffusion-v1-5', torch_dtype=torch.float16).to('cuda')
pipeline.load_lora_weights('OVAWARE/plixel-minecraft', weight_name='Plixel-SD-1.5.safetensors')
image = pipeline('Your custom prompt').images[0]
```

For more details, including weighting, merging and fusing LoRAs, check the [documentation on loading LoRAs in diffusers](https://huggingface.co/docs/diffusers/main/en/using-diffusers/loading_adapters)

