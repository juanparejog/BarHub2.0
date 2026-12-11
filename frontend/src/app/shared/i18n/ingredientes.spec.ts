import { traducirIngrediente } from './ingredientes';

/** Ingredientes de la carta: el bar los escribe en español y el cliente los ve en su idioma. */
describe('traducirIngrediente', () => {
  it('traduce los ingredientes habituales al portugués y al inglés', () => {
    expect(traducirIngrediente('Cebolla', 'en')).toBe('Onion');
    expect(traducirIngrediente('Cebolla', 'pt')).toBe('Cebola');
    expect(traducirIngrediente('Jamón serrano', 'en')).toBe('Serrano ham');
  });

  it('no distingue tildes, mayúsculas ni espacios de más, y respeta la mayúscula que puso el bar', () => {
    expect(traducirIngrediente('jamon   SERRANO', 'pt')).toBe('presunto serrano');
    expect(traducirIngrediente('Atun', 'en')).toBe('Tuna');
  });

  it('reconoce el plural de los que tiene en singular', () => {
    expect(traducirIngrediente('Tomates', 'en')).toBe('Tomato');
    expect(traducirIngrediente('Pimientos rojos', 'en')).toBe('Red pepper');
  });

  it('en español, o si no lo conoce, lo deja como lo escribió el bar', () => {
    expect(traducirIngrediente('Cebolla', 'es')).toBe('Cebolla');
    expect(traducirIngrediente('Salsa de la casa', 'en')).toBe('Salsa de la casa');
  });
});
