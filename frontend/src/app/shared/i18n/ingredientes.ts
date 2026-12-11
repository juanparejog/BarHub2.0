import type { Idioma } from './idiomas';

/**
 * Ingredientes habituales de un bar en portugués y en inglés. El bar escribe los ingredientes en
 * español; la carta los muestra traducidos si están aquí y, si no, tal cual. La cocina y los tickets
 * los ven siempre en español (es lo que se guarda en el pedido).
 */
const LISTA: ReadonlyArray<readonly [es: string, traducciones: readonly [pt: string, en: string]]> = [
  ['aceite', ['óleo', 'oil']],
  ['aceite de oliva', ['azeite', 'olive oil']],
  ['aceituna', ['azeitona', 'olive']],
  ['aceitunas', ['azeitonas', 'olives']],
  ['aguacate', ['abacate', 'avocado']],
  ['ajo', ['alho', 'garlic']],
  ['albahaca', ['manjericão', 'basil']],
  ['alcaparras', ['alcaparras', 'capers']],
  ['alioli', ['maionese de alho', 'garlic mayonnaise']],
  ['almendras', ['amêndoas', 'almonds']],
  ['anchoas', ['anchovas', 'anchovies']],
  ['arroz', ['arroz', 'rice']],
  ['atún', ['atum', 'tuna']],
  ['azúcar', ['açúcar', 'sugar']],
  ['bacalao', ['bacalhau', 'cod']],
  ['bacon', ['bacon', 'bacon']],
  ['beicon', ['bacon', 'bacon']],
  ['bechamel', ['bechamel', 'béchamel sauce']],
  ['berenjena', ['beringela', 'aubergine']],
  ['boquerones', ['biqueirões', 'fresh anchovies']],
  ['cacahuetes', ['amendoins', 'peanuts']],
  ['calabacín', ['curgete', 'courgette']],
  ['calamar', ['lula', 'squid']],
  ['canela', ['canela', 'cinnamon']],
  ['canónigos', ['alface-de-cordeiro', 'lamb\'s lettuce']],
  ['carne picada', ['carne picada', 'minced meat']],
  ['cebolla', ['cebola', 'onion']],
  ['cebolla caramelizada', ['cebola caramelizada', 'caramelised onion']],
  ['cebolla morada', ['cebola roxa', 'red onion']],
  ['cebollino', ['cebolinho', 'chives']],
  ['champiñones', ['cogumelos', 'mushrooms']],
  ['chistorra', ['chistorra', 'chistorra sausage']],
  ['chocolate', ['chocolate', 'chocolate']],
  ['chorizo', ['chouriço', 'chorizo']],
  ['cilantro', ['coentros', 'coriander']],
  ['coco', ['coco', 'coconut']],
  ['comino', ['cominhos', 'cumin']],
  ['espinacas', ['espinafres', 'spinach']],
  ['fresa', ['morango', 'strawberry']],
  ['fresas', ['morangos', 'strawberries']],
  ['frutos secos', ['frutos secos', 'nuts']],
  ['gambas', ['camarões', 'prawns']],
  ['garbanzos', ['grão-de-bico', 'chickpeas']],
  ['guacamole', ['guacamole', 'guacamole']],
  ['guindilla', ['malagueta', 'chilli']],
  ['guisantes', ['ervilhas', 'peas']],
  ['hamburguesa', ['hambúrguer', 'burger patty']],
  ['harina', ['farinha', 'flour']],
  ['hielo', ['gelo', 'ice']],
  ['hierbabuena', ['hortelã', 'mint']],
  ['huevo', ['ovo', 'egg']],
  ['huevo duro', ['ovo cozido', 'hard-boiled egg']],
  ['huevo frito', ['ovo estrelado', 'fried egg']],
  ['huevo de codorniz', ['ovo de codorniz', 'quail egg']],
  ['jalapeños', ['jalapeños', 'jalapeños']],
  ['jamón', ['presunto', 'ham']],
  ['jamón serrano', ['presunto serrano', 'serrano ham']],
  ['jamón ibérico', ['presunto ibérico', 'Iberian ham']],
  ['jamón york', ['fiambre', 'cooked ham']],
  ['jamón cocido', ['fiambre', 'cooked ham']],
  ['ketchup', ['ketchup', 'ketchup']],
  ['leche', ['leite', 'milk']],
  ['lechuga', ['alface', 'lettuce']],
  ['lima', ['lima', 'lime']],
  ['limón', ['limão', 'lemon']],
  ['lomo', ['lombo', 'pork loin']],
  ['maíz', ['milho', 'sweetcorn']],
  ['manzana', ['maçã', 'apple']],
  ['mantequilla', ['manteiga', 'butter']],
  ['mayonesa', ['maionese', 'mayonnaise']],
  ['mejillones', ['mexilhões', 'mussels']],
  ['mermelada', ['compota', 'jam']],
  ['miel', ['mel', 'honey']],
  ['morcilla', ['morcela', 'black pudding']],
  ['mostaza', ['mostarda', 'mustard']],
  ['mozzarella', ['mozzarella', 'mozzarella']],
  ['naranja', ['laranja', 'orange']],
  ['nata', ['natas', 'cream']],
  ['nata montada', ['chantilly', 'whipped cream']],
  ['nueces', ['nozes', 'walnuts']],
  ['orégano', ['orégãos', 'oregano']],
  ['pan', ['pão', 'bread']],
  ['pan de molde', ['pão de forma', 'sliced bread']],
  ['pan rallado', ['pão ralado', 'breadcrumbs']],
  ['pasas', ['passas', 'raisins']],
  ['patata', ['batata', 'potato']],
  ['patatas', ['batatas', 'potatoes']],
  ['patatas fritas', ['batatas fritas', 'chips']],
  ['pepinillos', ['pickles', 'gherkins']],
  ['pepino', ['pepino', 'cucumber']],
  ['pepperoni', ['pepperoni', 'pepperoni']],
  ['perejil', ['salsa', 'parsley']],
  ['pescado', ['peixe', 'fish']],
  ['picante', ['picante', 'chilli']],
  ['pimentón', ['colorau', 'paprika']],
  ['pimienta', ['pimenta', 'pepper']],
  ['pimiento', ['pimento', 'pepper']],
  ['pimientos', ['pimentos', 'peppers']],
  ['pimiento rojo', ['pimento vermelho', 'red pepper']],
  ['pimiento verde', ['pimento verde', 'green pepper']],
  ['pimientos de padrón', ['pimentos padrón', 'Padrón peppers']],
  ['piña', ['ananás', 'pineapple']],
  ['plátano', ['banana', 'banana']],
  ['pollo', ['frango', 'chicken']],
  ['puerro', ['alho-francês', 'leek']],
  ['pulpo', ['polvo', 'octopus']],
  ['queso', ['queijo', 'cheese']],
  ['queso de cabra', ['queijo de cabra', 'goat\'s cheese']],
  ['queso manchego', ['queijo manchego', 'Manchego cheese']],
  ['rebozado', ['panado', 'batter']],
  ['ron', ['rum', 'rum']],
  ['rúcula', ['rúcula', 'rocket']],
  ['sal', ['sal', 'salt']],
  ['sal gorda', ['sal grosso', 'coarse salt']],
  ['salchicha', ['salsicha', 'sausage']],
  ['salmón', ['salmão', 'salmon']],
  ['salsa', ['molho', 'sauce']],
  ['salsa barbacoa', ['molho barbecue', 'barbecue sauce']],
  ['salsa brava', ['molho bravo', 'spicy brava sauce']],
  ['salsa césar', ['molho César', 'Caesar dressing']],
  ['salsa de soja', ['molho de soja', 'soy sauce']],
  ['salsa rosa', ['molho cocktail', 'cocktail sauce']],
  ['sésamo', ['sésamo', 'sesame']],
  ['setas', ['cogumelos', 'wild mushrooms']],
  ['soda', ['soda', 'soda water']],
  ['ternera', ['vitela', 'beef']],
  ['tomate', ['tomate', 'tomato']],
  ['tomate frito', ['molho de tomate', 'tomato sauce']],
  ['tomate natural', ['tomate fresco', 'fresh tomato']],
  ['trufa', ['trufa', 'truffle']],
  ['vinagre', ['vinagre', 'vinegar']],
  ['vinagreta', ['vinagrete', 'vinaigrette']],
  ['yogur', ['iogurte', 'yoghurt']],
  ['zanahoria', ['cenoura', 'carrot']],
];

const INGREDIENTES: ReadonlyMap<string, readonly [string, string]> = new Map(
  LISTA.map(([es, traducciones]) => [clave(es), traducciones] as const)
);

/** Minúsculas, sin tildes y con espacios simples: «Jamón  Serrano» y «jamon serrano» son lo mismo. */
function clave(texto: string): string {
  return texto.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().replace(/\s+/g, ' ').trim();
}

function buscar(nombre: string): readonly [string, string] | undefined {
  const exacta = clave(nombre);
  // «Tomates» o «Pimientos rojos» no están: se prueba también sin la s del plural
  return INGREDIENTES.get(exacta) ?? INGREDIENTES.get(exacta.replace(/s\b/g, '')) ?? INGREDIENTES.get(exacta.replace(/es\b/g, ''));
}

/** El ingrediente en el idioma de la carta; en español, o si no se conoce, como lo escribió el bar. */
export function traducirIngrediente(nombre: string, idioma: Idioma): string {
  if (idioma === 'es') {
    return nombre;
  }
  const traducciones = buscar(nombre);
  if (!traducciones) {
    return nombre;
  }
  const traducido = traducciones[idioma === 'pt' ? 0 : 1];
  // Se respeta la mayúscula inicial que puso el bar
  return /^\p{Lu}/u.test(nombre.trim()) ? traducido.charAt(0).toUpperCase() + traducido.slice(1) : traducido;
}
